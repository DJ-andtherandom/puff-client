package com.example.puff.launcher;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Keeps the profile list in ~/PuffLauncher/profiles.json. */
public final class ProfileStore {
    public static final Path ROOT = Path.of(System.getProperty("user.home"), "PuffLauncher");
    private static final Path FILE = ROOT.resolve("profiles.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type LIST_TYPE = new TypeToken<List<Profile>>() {}.getType();

    private final List<Profile> profiles = new ArrayList<>();

    public ProfileStore() {
        load();
    }

    /** Each profile gets its own folder, so mods from one profile don't affect another. */
    public static Path profileDir(Profile profile) {
        return ROOT.resolve("profiles").resolve(profile.name);
    }

    public List<Profile> all() {
        return profiles;
    }

    public void add(Profile profile) {
        profiles.add(profile);
        save();
    }

    /** Removes the profile from the list only. Its files stay on disk. */
    public void remove(Profile profile) {
        profiles.remove(profile);
        save();
    }

    private void load() {
        if (!Files.exists(FILE)) return;
        try (Reader reader = Files.newBufferedReader(FILE)) {
            List<Profile> loaded = GSON.fromJson(reader, LIST_TYPE);
            if (loaded != null) profiles.addAll(loaded);
        } catch (IOException | RuntimeException e) {
            System.err.println("Could not read profiles: " + e.getMessage());
        }
    }

    private void save() {
        try {
            Files.createDirectories(ROOT);
            try (Writer writer = Files.newBufferedWriter(FILE)) {
                GSON.toJson(profiles, writer);
            }
        } catch (IOException e) {
            System.err.println("Could not save profiles: " + e.getMessage());
        }
    }
}
