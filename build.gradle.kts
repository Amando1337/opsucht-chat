plugins {
    id("net.labymod.labygradle")
    id("net.labymod.labygradle.addon")
}

val versions = providers.gradleProperty("net.labymod.minecraft-versions").get().split(";")

group = "de.amando"
version = providers.environmentVariable("VERSION").getOrElse("1.1.2")

labyMod {
    defaultPackageName = "de.amando.opsuchtchat"

    minecraft {
        registerVersion(versions.toTypedArray()) {
            runs {
                getByName("client") {
                    // When the property is set to true, you can log in with a Minecraft account
                    // devLogin = true
                }
            }
        }
    }

    addonInfo {
        namespace = "opsuchtchat"
        displayName = "OPSUCHT Chat"
        author = "Amando"
        description = "Tab-Chat für den deutschsprachigen Minecraft-Server OPSUCHT.net / Tabbed chat for the German Minecraft server OPSUCHT.net"
        minecraftVersion = "1.21.11<26.3"
        version = rootProject.version.toString()
    }
}

subprojects {
    plugins.apply("net.labymod.labygradle")
    plugins.apply("net.labymod.labygradle.addon")

    group = rootProject.group
    version = rootProject.version

    extensions.findByType(JavaPluginExtension::class.java)?.apply {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}