plugins {
    id("dev.kikugie.stonecutter")
    // named here once, so that every version below shares the same copy
    id("net.neoforged.moddev") version "2.0.147" apply false
    id("net.neoforged.moddev.legacyforge") version "2.0.147" apply false
}

stonecutter active "1.21.1"
