import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.jvm") version "2.0.21" apply false
    id("org.jlleitschuh.gradle.ktlint") version "12.1.2" apply false
    id("io.gitlab.arturbosch.detekt") version "1.23.8" apply false
    id("org.jetbrains.kotlinx.kover") version "0.9.1" apply false
}

// ----- Tests de la page web (app/src/main/assets/www/index.html) dans Node.js + jsdom : ./gradlew webTests -----
// Node.js 22.22 / 24.15 ou plus récent est cherché dans le PATH, puis aux emplacements d'installation courants
// (Windows : Program Files, nvm-windows, Volta, Scoop ; macOS / Linux : Homebrew, nvm). S'il est introuvable,
// une copie portable de Node.js 24 (LTS) est téléchargée une seule fois depuis nodejs.org, contrôlée par son
// empreinte SHA-256, dans ~/.gradle/mycar-node. Les dépendances sont figées par webtests/package-lock.json.
val isWindowsHost = System.getProperty("os.name").lowercase().contains("windows")
val nodeExeName = if (isWindowsHost) "node.exe" else "node"
val npmExeName = if (isWindowsHost) "npm.cmd" else "npm"
val versionRegex = Regex("""(\d+)\.(\d+)\.(\d+)""")

fun parseVersion(text: String): List<Int>? = versionRegex.find(text)?.groupValues?.drop(1)?.map { it.toInt() }

fun nodeSupported(v: List<Int>): Boolean = when (v[0]) {
    22 -> v[1] > 22 || (v[1] == 22 && v[2] >= 2)
    24 -> v[1] >= 15
    else -> v[0] >= 26
}

fun nodeVersionOf(dir: File): List<Int>? {
    val exe = File(dir, nodeExeName)
    if (!exe.isFile || !File(dir, npmExeName).exists()) return null
    return try {
        val proc = ProcessBuilder(exe.absolutePath, "--version").redirectErrorStream(true).start()
        val out = proc.inputStream.bufferedReader().readText()
        if (proc.waitFor(20, TimeUnit.SECONDS) && proc.exitValue() == 0) parseVersion(out) else null
    } catch (e: java.io.IOException) {
        null
    }
}

// Dossiers d'une version par sous-dossier (nvm) : du plus récent au plus ancien
fun versionDirs(root: File, sub: String): List<File> = (root.listFiles() ?: emptyArray())
    .filter { it.isDirectory && parseVersion(it.name) != null }
    .sortedByDescending { d -> parseVersion(d.name)!!.fold(0L) { acc, n -> acc * 100_000 + n } }
    .map { if (sub.isEmpty()) it else File(it, sub) }

fun nodeDirCandidates(): List<File> {
    val env = System.getenv()
    fun envOf(name: String) = env.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.takeIf { it.isNotBlank() }
    val home = File(System.getProperty("user.home"))
    val dirs = mutableListOf<File>()
    envOf("PATH")?.split(File.pathSeparator)?.map { it.trim().trim('"') }?.filter { it.isNotEmpty() }?.forEach { dirs += File(it) }
    listOfNotNull(envOf("NODE_HOME"), envOf("NVM_SYMLINK")).forEach {
        dirs += File(it)
        dirs += File(it, "bin")
    }
    envOf("VOLTA_HOME")?.let { dirs += File(it, "bin") }
    if (isWindowsHost) {
        listOfNotNull(envOf("ProgramFiles"), envOf("ProgramW6432"), envOf("ProgramFiles(x86)")).forEach { dirs += File(it, "nodejs") }
        envOf("LOCALAPPDATA")?.let {
            dirs += File(it, "Programs\\nodejs")
            dirs += File(it, "Volta\\bin")
        }
        envOf("NVM_HOME")?.let { dirs += versionDirs(File(it), "") }
        envOf("APPDATA")?.let { dirs += versionDirs(File(it, "nvm"), "") }
        dirs += File(home, "scoop\\apps\\nodejs-lts\\current")
        dirs += File(home, "scoop\\apps\\nodejs\\current")
    } else {
        dirs += listOf(File("/opt/homebrew/bin"), File("/usr/local/bin"), File("/usr/bin"))
        dirs += versionDirs(File(home, ".nvm/versions/node"), "bin")
    }
    return dirs.distinctBy { it.absolutePath.lowercase() }
}

fun sha256Of(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buf = ByteArray(1 shl 16)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            digest.update(buf, 0, n)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

fun downloadPortableNode(): File {
    val root = File(gradle.gradleUserHomeDir, "mycar-node")
    val os = System.getProperty("os.name").lowercase()
    fun binOf(dir: File) = if (isWindowsHost) dir else File(dir, "bin")
    versionDirs(root, "").filter { it.name.startsWith("node-v") }.map { binOf(it) }
        .firstOrNull { d -> nodeVersionOf(d)?.let { nodeSupported(it) } == true }?.let { return it }
    val arch = System.getProperty("os.arch").lowercase().let { if (it.contains("aarch64") || it.contains("arm64")) "arm64" else "x64" }
    val platform = when {
        isWindowsHost -> "win-$arch"
        os.contains("mac") -> "darwin-$arch"
        else -> "linux-$arch"
    }
    val ext = if (isWindowsHost) "zip" else "tar.gz"
    val index = URI("https://nodejs.org/dist/index.json").toURL().readText()
    val version = Regex("\"version\"\\s*:\\s*\"(v24\\.\\d+\\.\\d+)\"").find(index)?.groupValues?.get(1)
        ?: throw GradleException("Version de Node.js 24 introuvable sur nodejs.org : installe Node.js 24 LTS depuis https://nodejs.org")
    val name = "node-$version-$platform"
    val base = "https://nodejs.org/dist/$version/"
    val expected = URI(base + "SHASUMS256.txt").toURL().readText().lineSequence()
        .map { it.trim().split(Regex("\\s+")) }
        .firstOrNull { it.size == 2 && it[1] == "$name.$ext" }?.get(0)
        ?: throw GradleException("Empreinte de $name.$ext introuvable sur nodejs.org")
    root.mkdirs()
    val archive = File(root, "$name.$ext.part")
    logger.lifecycle("Téléchargement de Node.js $version ($platform) depuis nodejs.org…")
    URI(base + "$name.$ext").toURL().openStream().use { input -> archive.outputStream().use { input.copyTo(it) } }
    if (!sha256Of(archive).equals(expected, ignoreCase = true)) {
        archive.delete()
        throw GradleException(
            "Node.js téléchargé corrompu (empreinte SHA-256 différente) : relance, ou installe Node.js 24 LTS depuis https://nodejs.org"
        )
    }
    val tmp = File(root, "$name.tmp")
    tmp.deleteRecursively()
    tmp.mkdirs()
    if (ext == "zip") {
        val tmpPath = tmp.canonicalPath + File.separator
        ZipFile(archive).use { zip ->
            for (entry in zip.entries()) {
                val out = File(tmp, entry.name).canonicalFile
                if (!out.path.startsWith(tmpPath)) throw GradleException("Archive Node.js invalide : ${entry.name}")
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile.mkdirs()
                    zip.getInputStream(entry).use { input -> out.outputStream().use { input.copyTo(it) } }
                }
            }
        }
    } else {
        val proc = ProcessBuilder("tar", "-xzf", archive.absolutePath, "-C", tmp.absolutePath).inheritIO().start()
        if (proc.waitFor() != 0) throw GradleException("Extraction de $name.$ext impossible")
    }
    archive.delete()
    val target = File(root, name)
    target.deleteRecursively()
    if (!File(tmp, name).renameTo(target)) throw GradleException("Installation de Node.js impossible dans $root")
    tmp.deleteRecursively()
    return binOf(target)
}

// Dossier de node et npm : résolu une seule fois, à la première tâche qui en a besoin
val nodeBinDir: File by lazy {
    nodeDirCandidates().firstOrNull { d -> nodeVersionOf(d)?.let { nodeSupported(it) } == true }
        ?: run {
            logger.lifecycle(
                "Node.js 22.22 / 24.15 ou plus récent introuvable sur ce PC : une copie portable est installée pour les tests."
            )
            downloadPortableNode()
        }
}

// Lance npm avec le Node.js trouvé, placé en tête du PATH (npm en a besoin)
fun Exec.runNpm(vararg npmArgs: String) {
    workingDir = file("webtests")
    doFirst {
        val bin = nodeBinDir
        val env = this@runNpm.environment
        val key = env.keys.firstOrNull { it.equals("PATH", ignoreCase = true) } ?: "PATH"
        this@runNpm.environment(key, bin.absolutePath + File.pathSeparator + (env[key]?.toString() ?: ""))
        this@runNpm.commandLine(
            (if (isWindowsHost) listOf("cmd", "/c", File(bin, npmExeName).absolutePath) else listOf(File(bin, npmExeName).absolutePath)) +
                npmArgs
        )
        logger.lifecycle("Node.js ${nodeVersionOf(bin)?.joinToString(".")} : ${bin.absolutePath}")
    }
}

val webTestsInstall by tasks.registering(Exec::class) {
    group = "verification"
    description = "Installe les dépendances des tests de la page (webtests/node_modules)"
    runNpm("ci", "--no-audit", "--no-fund")
    inputs.file("webtests/package-lock.json")
    outputs.dir("webtests/node_modules")
}

tasks.register<Exec>("webTests") {
    group = "verification"
    description = "Teste la page web de MyCar (Node.js + jsdom)"
    dependsOn(webTestsInstall)
    runNpm("test")
}
