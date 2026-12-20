package level;

import entity.enemy.*;
import main.GamePanel;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Optional per-map population, shared by the game and the world editor. */
public final class EnemyPopulation {
    private EnemyPopulation() {}

    public enum Type {
        SLIME("S"), SPIKY_SLIME("Z"), REFLECTOR("R"), SKELETON("K");

        private final String code;
        Type(String code) { this.code = code; }
        public String code() { return code; }
        public boolean isSlime() { return this != SKELETON; }

        public Enemy create(GamePanel game) {
            return switch (this) {
                case SLIME -> new Enemy_Slime(game);
                case SPIKY_SLIME -> new Enemy_SpikySlime(game);
                case REFLECTOR -> new Enemy_Reflector(game);
                case SKELETON -> new Enemy_Skeleton(game);
            };
        }

        static Type fromCode(String code) {
            for (Type type : values()) if (type.code.equals(code)) return type;
            throw new IllegalArgumentException("Unknown enemy type: " + code);
        }
    }

    public record Spawn(Type type, int col, int row, String id, boolean newInVersionTwo) {
        public Spawn {
            Objects.requireNonNull(type);
            if (id == null || !id.matches("[A-Za-z0-9_.:-]+")) throw new IllegalArgumentException("Invalid enemy ID: " + id);
        }

        public Spawn at(int col, int row) { return new Spawn(type, col, row, id, newInVersionTwo); }

        public String persistenceId(String map) {
            // Newly authored IDs use the same map-scoped persistence as authored entities.
            return id.startsWith("spawn.") ? PlacedEntities.persistenceId(map, id) : id;
        }
    }

    public static String path(String map) {
        return (map.endsWith(".txt") ? map.substring(0, map.length() - 4) : map) + "_spawns.tsv";
    }

    public static List<Spawn> read(Reader reader) throws IOException {
        BufferedReader lines = new BufferedReader(reader);
        List<Spawn> result = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        int lineNumber = 0;
        for (String line; (line = lines.readLine()) != null;) {
            lineNumber++;
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] fields = line.split("\\s+");
            try {
                if (fields.length != 5 || !(fields[4].equals("true") || fields[4].equals("false")))
                    throw new IllegalArgumentException("Expected type, column, row, stable ID and version flag");
                Spawn spawn = new Spawn(Type.fromCode(fields[0]), Integer.parseInt(fields[1]), Integer.parseInt(fields[2]), fields[3], Boolean.parseBoolean(fields[4]));
                if (!ids.add(spawn.id())) throw new IllegalArgumentException("Duplicate enemy ID: " + spawn.id());
                result.add(spawn);
            } catch (IllegalArgumentException ex) {
                throw new IOException("Enemy population line " + lineNumber + ": " + ex.getMessage(), ex);
            }
        }
        return List.copyOf(result);
    }

    public static String write(List<Spawn> spawns) {
        StringBuilder text = new StringBuilder("# type col row stable-id new-in-version-2\n");
        for (Spawn spawn : spawns) {
            text.append(spawn.type().code()).append(' ').append(spawn.col()).append(' ').append(spawn.row())
                    .append(' ').append(spawn.id()).append(' ').append(spawn.newInVersionTwo()).append('\n');
        }
        return text.toString();
    }

    public static List<Spawn> load(String map) {
        return loadResource(path(map), false);
    }

    private static List<Spawn> loadResource(String resource, boolean required) {
        try (InputStream input = EnemyPopulation.class.getClassLoader().getResourceAsStream(resource)) {
            if (input == null) {
                if (required) throw new IOException("Missing resource: " + resource);
                return List.of();
            }
            return read(new InputStreamReader(input, StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read enemy population: " + resource, ex);
        }
    }

    // Historical spawn locations and types for migrating saves written before the editor.
    // This resource is never used to place the live map population.
    private static final class LegacyForest {
        static final List<Spawn> SPAWNS = loadResource("maps/legacy/forest1_spawns.tsv", true);
        static final Map<String, Spawn> BY_ID = SPAWNS.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(Spawn::id, spawn -> spawn));
    }

    public static List<Spawn> legacyForestPopulation() { return LegacyForest.SPAWNS; }
    static Spawn legacyForestSpawn(String id) { return LegacyForest.BY_ID.get(id); }

    public static void apply(GamePanel game, List<Spawn> spawns) {
        String map = game.tileM.currentMapPath();
        for (Spawn spawn : spawns) {
            if (spawn.col() < 0 || spawn.row() < 0 || spawn.col() >= game.tileM.getWorldCols() || spawn.row() >= game.tileM.getWorldRows())
                throw new IllegalArgumentException("Enemy outside map: " + spawn.id());
            String id = spawn.persistenceId(map);
            if (game.narrative.state.has("collected." + id) || game.entities.enemies().stream().anyMatch(enemy -> enemy.persistenceId.equals(id))) continue;
            Enemy enemy = game.entities.addEnemy(spawn.type().create(game), spawn.col(), spawn.row());
            enemy.persistenceId = id;
            String[] old = spawn.id().split(":");
            enemy.relocatedSnapshot = old.length == 3 && (!old[1].equals("" + spawn.col()) || !old[2].equals("" + spawn.row()));
            enemy.newInWorldVersion = spawn.newInVersionTwo();
            enemy.territoryRadius = game.tileSize * (ForestProgress.isDojoEnemy(id) ? 6 : 10);
        }
    }
}
