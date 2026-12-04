package com.example.puff.launcher;

/** One launcher profile: a name, a Minecraft version, and a loader. Mods live in its own folder. */
public class Profile {
    public String name;
    public String gameVersion;
    public String loader;

    public Profile() {} // Gson needs a no-arg constructor

    public Profile(String name, String gameVersion, String loader) {
        this.name = name;
        this.gameVersion = gameVersion;
        this.loader = loader;
    }

    @Override
    public String toString() {
        return name + "  (" + loader + " " + gameVersion + ")";
    }
}
