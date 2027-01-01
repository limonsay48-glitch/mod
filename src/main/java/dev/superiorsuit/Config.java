package dev.superiorsuit;

import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;

public class Config {
    public float maxEnergy = 1000, energyRegen = 2;
    public float repulsorDamage = 8, repulsorCost = 40;
    public float unibeamDamage = 30, unibeamCost = 400;
    public int repulsorCooldown = 10, unibeamCooldown = 100, puddleCooldown = 100;
    public float flySpeed = 0.15f, rageHealth = 8;

    public static Config load() {
        var gson = new GsonBuilder().setPrettyPrinting().create();
        Path path = FabricLoader.getInstance().getConfigDir().resolve("superiorsuit.json");
        try {
            if (Files.exists(path)) return gson.fromJson(Files.readString(path), Config.class);
            Config c = new Config();
            Files.writeString(path, gson.toJson(c));
            return c;
        } catch (Exception e) {
            System.err.println("[superiorsuit] config error: " + e);
            return new Config();
        }
    }
}
