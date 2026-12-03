package edu.towson.cosc442.halls7800.gen;

import edu.towson.cosc442.halls7800.engine.ActionRules;
import edu.towson.cosc442.halls7800.util.Rng;
import edu.towson.cosc442.halls7800.util.SplitMixRng;
import edu.towson.cosc442.halls7800.world.Floor;
import edu.towson.cosc442.halls7800.world.Room;
import edu.towson.cosc442.halls7800.world.Terrain;
import edu.towson.cosc442.halls7800.world.Zone;
import java.util.List;

/**
 * Builds a random floor for a depth from a seed.
 *
 * <p>Generation runs in three steps — {@link RoomPlacer}, {@link CorridorCarver},
 * {@link RoomDecorator} — and the result is checked by {@link FloorValidator}. If a floor is
 * invalid, the generator tries again with the same random stream (so retries are also
 * reproducible). After {@link #MAX_ATTEMPTS} failures it returns a fixed fallback layout.
 *
 * <p>The same depth, seed and generation rules always produce exactly the same floor.
 */
public class DungeonGenerator {

    /** Generation attempts before falling back to the simple layout. */
    public static final int MAX_ATTEMPTS = 25;

    /** Fewest rooms a generated floor may have. */
    static final int MIN_ROOMS = 3;

    private final RoomPlacer placer = new RoomPlacer();
    private final CorridorCarver carver = new CorridorCarver();
    private final RoomDecorator decorator = new RoomDecorator();
    private final FloorValidator validator = new FloorValidator();
    private final ActionRules rules;
    private int lastAttempts;
    private boolean lastUsedFallback;

    /** Creates a generator for a new run. */
    public DungeonGenerator() {
        this(ActionRules.CURRENT);
    }

    DungeonGenerator(ActionRules rules) {
        this.rules = rules;
    }

    /**
     * Generates a floor.
     *
     * @param depth a depth in a generated zone
     * @param seed the layout seed for this floor
     * @param needsExit whether to place a down staircase
     * @return a generated floor or the fallback layout for this run's rules
     * @throws IllegalArgumentException if the depth is not in a generated zone
     */
    public Floor generate(int depth, long seed, boolean needsExit) {
        return generate(depth, seed, needsExit, MAX_ATTEMPTS);
    }

    /** Generates with a bounded attempt budget. A zero budget goes straight to the fallback. */
    Floor generate(int depth, long seed, boolean needsExit, int attemptLimit) {
        Zone zone = Zone.forDepth(depth);
        if (!zone.isGenerated()) {
            throw new IllegalArgumentException(zone + " floors are hand-drawn, not generated");
        }
        Rng rng = new SplitMixRng(seed);
        for (int attempt = 1; attempt <= attemptLimit; attempt++) {
            Floor floor = attempt(depth, zone, rng, needsExit);
            if (floor != null && validator.validate(floor, needsExit).isEmpty()) {
                lastAttempts = attempt;
                lastUsedFallback = false;
                return floor;
            }
        }
        lastAttempts = attemptLimit;
        lastUsedFallback = true;
        return fallback(depth, zone, needsExit);
    }

    private Floor attempt(int depth, Zone zone, Rng rng, boolean needsExit) {
        Floor floor = new Floor(zone.width(), zone.height(), depth, zone.floorName(depth));
        List<Room> rooms = placer.place(floor, zone, rng);
        if (rooms.size() < MIN_ROOMS) {
            return null;
        }
        carver.connect(floor, rooms, zone, rng);
        rooms.forEach(floor::addRoom);
        decorator.decorate(floor, rooms, zone, rng, needsExit);
        return floor;
    }

    private Floor fallback(int depth, Zone zone, boolean needsExit) {
        Floor floor = new Floor(zone.width(), zone.height(), depth, zone.floorName(depth));
        List<Room> rooms = rules.usesExpandedFallback() ? expandedFallbackRooms(zone) : List.of(
                new Room(0, 3, 3, 8, 6),
                new Room(1, zone.width() - 12, zone.height() - 10, 8, 6));
        for (Room room : rooms) {
            room.interior().forEach(p -> floor.setTerrain(p, Terrain.FLOOR));
            floor.addRoom(room);
        }
        for (int i = 1; i < rooms.size(); i++) {
            CorridorCarver.carve(floor, rooms.get(i - 1).center(), rooms.get(i).center(), true);
        }
        Room entrance = rooms.get(0);
        entrance.setRole(Room.Role.ENTRANCE);
        floor.setTerrain(entrance.center(), Terrain.STAIRS_UP);
        floor.setEntrance(entrance.center());
        if (needsExit) {
            Room exit = rooms.get(rooms.size() - 1);
            exit.setRole(Room.Role.EXIT);
            floor.setTerrain(exit.center(), Terrain.STAIRS_DOWN);
            floor.setExit(exit.center());
        }
        return floor;
    }

    private static List<Room> expandedFallbackRooms(Zone zone) {
        // The three interiors alone clear the validator's open-area minimum in every generated zone.
        int roomWidth = zone.width() / 5;
        int roomHeight = zone.height() / 4;
        return List.of(
                new Room(0, 3, 3, roomWidth, roomHeight),
                new Room(1, (zone.width() - roomWidth) / 2, (zone.height() - roomHeight) / 2,
                        roomWidth, roomHeight),
                new Room(2, zone.width() - roomWidth - 4, zone.height() - roomHeight - 4,
                        roomWidth, roomHeight));
    }

    /** @return number of attempts the most recent {@link #generate} call needed */
    public int lastAttempts() {
        return lastAttempts;
    }

    /** @return {@code true} if the most recent call had to return the fallback layout */
    public boolean lastUsedFallback() {
        return lastUsedFallback;
    }
}
