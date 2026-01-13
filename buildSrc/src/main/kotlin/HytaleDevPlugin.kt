import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.Copy
import org.gradle.api.DefaultTask
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.kotlin.dsl.*
import java.io.File
import java.net.URL
import java.nio.file.Files
import java.util.zip.ZipFile
import javax.inject.Inject

/**
 * Extension for configuring Hytale development environment
 */
open class HytaleDevExtension @Inject constructor(project: Project) {
    /** Patchline to download: "release" or "beta" */
    var patchline: String = "release"
    
    /** Memory allocation for server (e.g., "4G", "8G") */
    var memory: String = "4G"
    
    /** Server UDP port */
    var serverPort: Int = 5520
    
    /** Disable Sentry crash reporting (recommended for development) */
    var disableSentry: Boolean = true
    
    /** Accept early/experimental plugin APIs */
    var acceptEarlyPlugins: Boolean = false
    
    /** Auth mode: "authenticated" or "offline" */
    var authMode: String = "authenticated"
}

/**
 * Plugin that sets up Hytale development environment
 */
class HytaleDevPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create<HytaleDevExtension>("hytaleDev", project)
        
        val hytaleDir = project.file(".hytale")
        val downloaderDir = File(hytaleDir, "downloader")
        val gameDir = File(hytaleDir, "game")
        val serverDir = File(gameDir, "Server")
        val runDir = project.file("run")
        
        // Task: Download the Hytale Downloader CLI
        val downloadCli = project.tasks.register<DownloadHytaleCliTask>("downloadHytaleCli") {
            group = "hytale"
            description = "Downloads the Hytale Downloader CLI"
            outputDir.set(downloaderDir)
        }
        
        // Task: Download game files using the CLI (requires OAuth)
        val downloadServer = project.tasks.register<DownloadHytaleServerTask>("downloadServer") {
            group = "hytale"
            description = "Downloads Hytale server files (requires authentication)"
            dependsOn(downloadCli)
            
            downloaderPath.set(File(downloaderDir, getDownloaderExecutable()))
            gameDirectory.set(gameDir)
            patchline.set(extension.patchline)
        }
        
        // Task: Extract server JAR to libs for compilation
        val extractServerJar = project.tasks.register<ExtractServerJarTask>("extractServerJar") {
            group = "hytale"
            description = "Extracts server JAR to libs directory for compilation"
            dependsOn(downloadServer)
            
            serverDirectory.set(serverDir)
            outputJar.set(project.file("libs/hytale-server.jar"))
        }
        
        // Task: Decompile the server JAR for reference
        val decompileServer = project.tasks.register<DecompileServerTask>("decompileServer") {
            group = "hytale"
            description = "Decompiles the Hytale server JAR for API reference"
            dependsOn(extractServerJar)
            
            serverJar.set(project.file("libs/hytale-server.jar"))
            outputDir.set(project.file("libs/hytale-server-sources"))
        }
        
        // Task: Full setup (download + decompile)
        project.tasks.register("setupHytale") {
            group = "hytale"
            description = "Complete setup: download server and decompile for development"
            dependsOn(decompileServer)
            
            doLast {
                println()
                println("=" .repeat(60))
                println("Hytale Development Environment Ready!")
                println("=" .repeat(60))
                println()
                println("Server JAR: libs/hytale-server.jar")
                println("Decompiled sources: libs/hytale-server-sources/")
                println()
                println("You can now:")
                println("  - Build your plugin: ./gradlew shadowJar")
                println("  - Run the server: ./gradlew runServer")
                println()
            }
        }
        
        // Task: Run the Hytale server with the plugin
        val runServer = project.tasks.register<RunHytaleServerTask>("runServer") {
            group = "hytale"
            description = "Builds and runs the Hytale server with your plugin"
            dependsOn(project.tasks.named("shadowJar"))
            
            serverDirectory.set(serverDir)
            assetsPath.set(File(gameDir, "Assets.zip"))
            runDirectory.set(runDir)
            pluginJar.set(project.layout.buildDirectory.file("libs/${project.name}-${project.version}.jar"))
            
            memory.set(extension.memory)
            serverPort.set(extension.serverPort)
            disableSentry.set(extension.disableSentry)
            acceptEarlyPlugins.set(extension.acceptEarlyPlugins)
            authMode.set(extension.authMode)
        }
        
        // Make compileJava depend on extractServerJar if libs/hytale-server.jar doesn't exist
        project.afterEvaluate {
            if (!project.file("libs/hytale-server.jar").exists()) {
                project.tasks.named("compileJava") {
                    dependsOn(extractServerJar)
                }
            }
        }
    }
    
    private fun getDownloaderExecutable(): String {
        val os = System.getProperty("os.name").lowercase()
        return when {
            os.contains("win") -> "hytale-downloader-windows-amd64.exe"
            os.contains("mac") -> throw IllegalStateException("macOS is not yet supported by the Hytale CLI. Use Windows or Linux.")
            else -> "hytale-downloader-linux-amd64"
        }
    }
}

/**
 * Downloads the Hytale Downloader CLI
 */
abstract class DownloadHytaleCliTask : DefaultTask() {
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty
    
    @TaskAction
    fun download() {
        val dir = outputDir.get().asFile
        dir.mkdirs()
        
        val zipFile = File(dir, "hytale-downloader.zip")
        val executable = File(dir, getDownloaderExecutable())
        
        if (executable.exists()) {
            println("Hytale Downloader CLI already exists")
            return
        }
        
        println("Downloading Hytale Downloader CLI...")
        URL("https://downloader.hytale.com/hytale-downloader.zip").openStream().use { input ->
            zipFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        
        println("Extracting...")
        ZipFile(zipFile).use { zip ->
            zip.entries().asSequence().forEach { entry ->
                val destFile = File(dir, entry.name)
                if (entry.isDirectory) {
                    destFile.mkdirs()
                } else {
                    destFile.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    // Make executable on Unix
                    if (!System.getProperty("os.name").lowercase().contains("win")) {
                        destFile.setExecutable(true)
                    }
                }
            }
        }
        
        zipFile.delete()
        println("Hytale Downloader CLI ready at: ${executable.absolutePath}")
    }
    
    private fun getDownloaderExecutable(): String {
        val os = System.getProperty("os.name").lowercase()
        return when {
            os.contains("win") -> "hytale-downloader-windows-amd64.exe"
            os.contains("mac") -> throw IllegalStateException("macOS is not yet supported by the Hytale CLI. Use Windows or Linux.")
            else -> "hytale-downloader-linux-amd64"
        }
    }
}

/**
 * Downloads Hytale server files using the CLI (requires OAuth authentication)
 */
abstract class DownloadHytaleServerTask : DefaultTask() {
    @get:InputFile
    abstract val downloaderPath: RegularFileProperty
    
    @get:OutputDirectory
    abstract val gameDirectory: DirectoryProperty
    
    @get:Input
    abstract val patchline: Property<String>
    
    @TaskAction
    fun download() {
        val downloader = downloaderPath.get().asFile
        val gameDir = gameDirectory.get().asFile
        val serverJar = File(gameDir, "Server/HytaleServer.jar")
        
        if (serverJar.exists()) {
            println("Hytale server already downloaded")
            return
        }
        
        gameDir.mkdirs()
        val gameZip = File(gameDir, "game.zip")
        
        println()
        println("=" .repeat(60))
        println("HYTALE SERVER DOWNLOAD")
        println("=" .repeat(60))
        println()
        println("This will open a browser for authentication.")
        println("Visit the URL shown and enter the code to authenticate.")
        println()
        
        val args = mutableListOf(
            "-download-path", gameZip.absolutePath,
            "-skip-update-check"
        )
        
        if (patchline.get() != "release") {
            args.addAll(listOf("-patchline", patchline.get()))
        }
        
        val process = ProcessBuilder(listOf(downloader.absolutePath) + args)
            .directory(downloader.parentFile)
            .redirectErrorStream(true)
            .start()
        
        // Stream output in real-time so user can see the OAuth URL
        val outputThread = Thread {
            process.inputStream.bufferedReader().use { reader ->
                reader.lineSequence().forEach { line ->
                    println(line)
                }
            }
        }
        outputThread.start()
        
        // Pass stdin through for any interactive prompts
        val inputThread = Thread {
            try {
                System.`in`.copyTo(process.outputStream)
            } catch (e: Exception) {
                // Ignore - process may have ended
            }
        }
        inputThread.isDaemon = true
        inputThread.start()
        
        val exitCode = process.waitFor()
        outputThread.join()
        
        if (exitCode != 0) {
            throw RuntimeException("Hytale download failed with exit code $exitCode")
        }
        
        if (!gameZip.exists()) {
            throw RuntimeException("Download completed but game.zip not found")
        }
        
        println("Extracting game files...")
        ZipFile(gameZip).use { zip ->
            zip.entries().asSequence().forEach { entry ->
                val destFile = File(gameDir, entry.name)
                if (entry.isDirectory) {
                    destFile.mkdirs()
                } else {
                    destFile.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
        }
        
        gameZip.delete()
        println("Hytale server files extracted to: ${gameDir.absolutePath}")
    }
}

/**
 * Copies the server JAR to libs for compilation
 */
abstract class ExtractServerJarTask : DefaultTask() {
    @get:InputDirectory
    abstract val serverDirectory: DirectoryProperty
    
    @get:OutputFile
    abstract val outputJar: RegularFileProperty
    
    @TaskAction
    fun extract() {
        val serverDir = serverDirectory.get().asFile
        val serverJar = File(serverDir, "HytaleServer.jar")
        val output = outputJar.get().asFile
        
        if (!serverJar.exists()) {
            throw RuntimeException("Server JAR not found at: ${serverJar.absolutePath}\nRun './gradlew downloadServer' first.")
        }
        
        output.parentFile?.mkdirs()
        serverJar.copyTo(output, overwrite = true)
        println("Server JAR copied to: ${output.absolutePath}")
    }
}

/**
 * Decompiles the server JAR using Vineflower
 */
abstract class DecompileServerTask : DefaultTask() {
    @get:InputFile
    abstract val serverJar: RegularFileProperty
    
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty
    
    @TaskAction
    fun decompile() {
        val jar = serverJar.get().asFile
        val output = outputDir.get().asFile
        
        if (!jar.exists()) {
            throw RuntimeException("Server JAR not found: ${jar.absolutePath}")
        }
        
        if (output.exists() && output.listFiles()?.isNotEmpty() == true) {
            println("Decompiled sources already exist at: ${output.absolutePath}")
            return
        }
        
        output.mkdirs()
        
        println("Decompiling Hytale server JAR...")
        println("This may take a few minutes...")
        
        // Use Vineflower for decompilation
        org.jetbrains.java.decompiler.main.decompiler.ConsoleDecompiler.main(
            arrayOf(
                "-dgs=1",  // Decompile generic signatures
                "-den=1",  // Decompile enumerations
                "-lit=1",  // Output numeric literals as-is
                "-asc=1",  // ASCII string characters
                "-log=WARN",
                jar.absolutePath,
                output.absolutePath
            )
        )
        
        // Extract the decompiled JAR
        val decompiledJar = File(output, jar.name)
        if (decompiledJar.exists()) {
            ZipFile(decompiledJar).use { zip ->
                zip.entries().asSequence().forEach { entry ->
                    if (entry.name.endsWith(".java")) {
                        val destFile = File(output, entry.name)
                        destFile.parentFile?.mkdirs()
                        zip.getInputStream(entry).use { input ->
                            destFile.outputStream().use { out ->
                                input.copyTo(out)
                            }
                        }
                    }
                }
            }
            decompiledJar.delete()
        }
        
        println("Decompilation complete: ${output.absolutePath}")
    }
}

/**
 * Runs the Hytale server with the plugin
 */
abstract class RunHytaleServerTask : DefaultTask() {
    @get:InputDirectory
    abstract val serverDirectory: DirectoryProperty
    
    @get:InputFile
    abstract val assetsPath: RegularFileProperty
    
    @get:OutputDirectory
    abstract val runDirectory: DirectoryProperty
    
    @get:InputFile
    abstract val pluginJar: RegularFileProperty
    
    @get:Input
    abstract val memory: Property<String>
    
    @get:Input
    abstract val serverPort: Property<Int>
    
    @get:Input
    abstract val disableSentry: Property<Boolean>
    
    @get:Input
    abstract val acceptEarlyPlugins: Property<Boolean>
    
    @get:Input
    abstract val authMode: Property<String>
    
    @TaskAction
    fun run() {
        val serverDir = serverDirectory.get().asFile
        val serverJar = File(serverDir, "HytaleServer.jar")
        val assets = assetsPath.get().asFile
        val runDir = runDirectory.get().asFile
        val plugin = pluginJar.get().asFile
        
        if (!serverJar.exists()) {
            throw RuntimeException("Server JAR not found. Run './gradlew downloadServer' first.")
        }
        
        if (!assets.exists()) {
            throw RuntimeException("Assets.zip not found. Run './gradlew downloadServer' first.")
        }
        
        // Setup run directory
        runDir.mkdirs()
        val pluginsDir = File(runDir, "mods")
        pluginsDir.mkdirs()
        
        // Copy plugin to mods folder
        val destPlugin = File(pluginsDir, plugin.name)
        plugin.copyTo(destPlugin, overwrite = true)
        println("Plugin copied to: ${destPlugin.absolutePath}")
        
        // Build JVM args
        val jvmArgs = mutableListOf(
            "-Xms${memory.get()}",
            "-Xmx${memory.get()}"
        )
        
        // Check for AOT cache
        val aotCache = File(serverDir, "HytaleServer.aot")
        if (aotCache.exists()) {
            jvmArgs.add("-XX:AOTCache=${aotCache.absolutePath}")
        }
        
        // Build server args
        val serverArgs = mutableListOf(
            "--assets", assets.absolutePath,
            "--bind", "0.0.0.0:${serverPort.get()}"
        )
        
        if (authMode.get() == "offline") {
            serverArgs.addAll(listOf("--auth-mode", "offline"))
        }
        
        if (disableSentry.get()) {
            serverArgs.add("--disable-sentry")
        }
        
        if (acceptEarlyPlugins.get()) {
            serverArgs.add("--accept-early-plugins")
        }
        
        println()
        println("=" .repeat(60))
        println("Starting Hytale Server")
        println("=" .repeat(60))
        println()
        println("Memory: ${memory.get()}")
        println("Port: ${serverPort.get()}/udp")
        println("Plugin: ${plugin.name}")
        println()
        println("Press Ctrl+C to stop the server")
        println()
        
        val command = listOf("java") + jvmArgs + listOf("-jar", serverJar.absolutePath) + serverArgs
        
        val process = ProcessBuilder(command)
            .directory(runDir)
            .inheritIO()
            .start()
        
        Runtime.getRuntime().addShutdownHook(Thread {
            if (process.isAlive) {
                println("\nStopping server...")
                process.destroy()
            }
        })
        
        process.waitFor()
    }
}
