package dev.giveaway.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** The catalog of all 173 games. Add your own at the bottom of a section. */
public final class Games {
    public enum Mechanic { DRAW, PICK, NUMBER, CLOSEST, UNIQUE, ROLL, TYPE, SCRAMBLE, BACKWARDS, MISSING, MATH, TRIVIA }
    public enum Style { REEL, ELIMINATION, RACE }

    /** data: PICK = choices, TYPE/SCRAMBLE/BACKWARDS/MISSING = words, TRIVIA = "question|answer". */
    public record Game(String category, String name, Mechanic mechanic, int number, Style style, List<String> data) {}

    public static final List<Game> ALL = new ArrayList<>();

    private static void add(String cat, String name, Mechanic m, int number, Style style, List<String> data) {
        ALL.add(new Game(cat, name, m, number, style, data));
    }

    public static List<String> categories() {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (Game g : ALL) set.add(g.category());
        return List.copyOf(set);
    }

    public static List<Game> in(String category) {
        return ALL.stream().filter(g -> g.category().equals(category)).toList();
    }

    private static List<String> w(String words) { return List.of(words.split(",")); }

    private static final List<Map.Entry<String, List<String>>> THEMES = List.of(
        Map.entry("Mobs", w("creeper,zombie,skeleton,enderman,spider,witch,slime,phantom,drowned,pillager")),
        Map.entry("Blocks", w("obsidian,cobblestone,deepslate,sandstone,netherrack,glowstone,bookshelf,terracotta,prismarine,basalt")),
        Map.entry("Items", w("elytra,totem,compass,clock,saddle,bucket,shears,spyglass,lead,brush")),
        Map.entry("Biomes", w("desert,jungle,savanna,badlands,taiga,swamp,meadow,plains,mangrove,grove")),
        Map.entry("Foods", w("steak,porkchop,bread,cookie,carrot,potato,melon,apple,cake,beetroot")),
        Map.entry("Tools", w("pickaxe,shovel,hoe,axe,shears,flint,brush,compass,bucket,spyglass")),
        Map.entry("Ores", w("diamond,emerald,netherite,redstone,lapis,copper,iron,gold,coal,quartz")),
        Map.entry("Potions", w("strength,swiftness,healing,poison,weakness,leaping,harming,slowness,invisibility,regeneration")),
        Map.entry("Enchants", w("mending,unbreaking,sharpness,fortune,efficiency,protection,looting,infinity,riptide,thorns")),
        Map.entry("Structures", w("stronghold,mansion,monument,bastion,fortress,village,outpost,shipwreck,igloo,mineshaft")),
        Map.entry("Nether", w("ghast,blaze,piglin,hoglin,strider,zoglin,magma,soulsand,netherwart,shroomlight")),
        Map.entry("End", w("shulker,endermite,purpur,chorus,elytra,dragon,gateway,endstone,crystal,shell")),
        Map.entry("Ocean", w("dolphin,turtle,guardian,squid,salmon,kelp,coral,conduit,trident,axolotl")),
        Map.entry("Farm", w("wheat,pumpkin,melon,sugarcane,cactus,bamboo,composter,scarecrow,harvest,seeds")),
        Map.entry("Redstone", w("piston,observer,hopper,dropper,dispenser,repeater,comparator,lever,target,crafter")),
        Map.entry("Armor", w("helmet,chestplate,leggings,boots,netherite,diamond,leather,chainmail,turtleshell,shield")),
        Map.entry("Animals", w("panda,parrot,rabbit,llama,camel,sniffer,armadillo,wolf,ocelot,frog")),
        Map.entry("Colors", w("crimson,warped,magenta,purple,orange,yellow,lime,cyan,brown,white")),
        Map.entry("Weapons", w("sword,crossbow,trident,mace,arrow,snowball,firework,anvil,tnt,fireball")),
        Map.entry("SMP Life", w("spawner,auction,shards,teleport,homes,shulker,trading,raiding,basefinding,grinding"))
    );

    static {
        // Lucky Draws (15)
        String[] draws = {"Diamond Reel", "Netherite Reel", "Emerald Reel", "Ender Reel", "Golden Reel",
            "Creeper Elimination", "TNT Elimination", "Wither Elimination", "Lava Floor", "Void Drop",
            "Horse Race", "Boat Race", "Minecart Race", "Pig Race", "Strider Race"};
        for (int i = 0; i < draws.length; i++)
            add("Lucky Draws", draws[i], Mechanic.DRAW, 0, Style.values()[i / 5], List.of());

        // Pick a Side (24)
        String[][] picks = {
            {"Heads or Tails", "heads,tails"}, {"Red or Black", "red,black"}, {"Left or Right", "left,right"},
            {"Nether or End", "nether,end"}, {"Creeper or Zombie", "creeper,zombie"}, {"Diamond or Emerald", "diamond,emerald"},
            {"Sun or Moon", "sun,moon"}, {"High or Low", "high,low"}, {"Odd or Even", "odd,even"},
            {"Lava or Water", "lava,water"}, {"Three Chests", "1,2,3"}, {"Five Chests", "1,2,3,4,5"},
            {"Four Doors", "north,south,east,west"}, {"Rock Paper Scissors", "rock,paper,scissors"},
            {"Ore Vein", "coal,iron,gold,diamond"}, {"Armor Stand", "helmet,chest,legs,boots"},
            {"Wool Color", "red,blue,green,yellow"}, {"Which Villager", "farmer,cleric,mason,smith"},
            {"Which Portal", "blue,purple,black"}, {"Safe Block", "sand,gravel,stone,dirt,wood,glass"},
            {"Shulker Shuffle", "1,2,3,4"}, {"Dragon Breath", "fire,ice,poison"},
            {"Mine the Block", "a,b,c,d,e,f,g,h"}, {"Lucky Season", "spring,summer,fall,winter"}};
        for (String[] p : picks) add("Pick a Side", p[0], Mechanic.PICK, 30, Style.REEL, w(p[1]));

        // Number games
        String[] exact = {"Chest", "Spawner", "Shard", "Vault", "Beacon", "Totem", "Anvil", "Portal"};
        int[] ranges = {10, 25, 50, 75, 100, 150, 200, 250, 300, 500, 750, 1000, 1500, 2000, 5000, 10000};
        for (int i = 0; i < 16; i++)
            add("Guess the Number", exact[i % 8] + " 1-" + ranges[i], Mechanic.NUMBER, ranges[i], Style.REEL, List.of());
        int[] close = {50, 100, 500, 1000, 5000, 10000, 50000, 100000, 500000, 1000000};
        for (int r : close) add("Closest Wins", "Closest to 1-" + r, Mechanic.CLOSEST, r, Style.REEL, List.of());
        int[] uniq = {5, 10, 15, 20, 30, 50, 75, 100};
        for (int r : uniq) add("Lowest Unique", "Unique 1-" + r, Mechanic.UNIQUE, r, Style.REEL, List.of());
        int[] dice = {4, 6, 8, 10, 12, 20, 50, 64, 100, 500, 1000, 10000};
        for (int d : dice) add("Dice Rolls", "Roll d" + d, Mechanic.ROLL, d, Style.REEL, List.of());

        // Word games (20 + 18 + 14 + 14)
        for (var t : THEMES) add("Type Race", "Type: " + t.getKey(), Mechanic.TYPE, 45, Style.REEL, t.getValue());
        for (var t : THEMES.subList(0, 18)) add("Unscramble", "Scramble: " + t.getKey(), Mechanic.SCRAMBLE, 60, Style.REEL, t.getValue());
        for (var t : THEMES.subList(0, 14)) add("Backwards", "Reverse: " + t.getKey(), Mechanic.BACKWARDS, 60, Style.REEL, t.getValue());
        for (var t : THEMES.subList(0, 14)) add("Missing Letters", "Fill In: " + t.getKey(), Mechanic.MISSING, 60, Style.REEL, t.getValue());

        // Math (12): number picks the difficulty 0..11
        String[] math = {"Easy Add", "Big Add", "Subtract", "Big Subtract", "Times Tables", "Big Times",
            "Divide", "Add Three", "Times Then Add", "Stacks to Items", "Squares", "Mixed Chaos"};
        for (int i = 0; i < math.length; i++) add("Math Race", math[i], Mechanic.MATH, i, Style.REEL, List.of());

        // Trivia (10)
        trivia("Crafting", "How many planks does a crafting table take?|4", "How many diamonds make a pickaxe?|3",
            "How many iron ingots make a bucket?|3", "How many obsidian are in an enchanting table?|4");
        trivia("Mobs", "Which mob explodes?|creeper", "Which mob drops ender pearls?|enderman",
            "Which mob drops blaze rods?|blaze", "Which mob drops gunpowder and flies?|ghast");
        trivia("Nether", "Which mob do you barter gold with?|piglin", "Which mob can you ride on lava?|strider",
            "What metal do you get from ancient debris?|netherite", "Which boss do you build with soul sand?|wither");
        trivia("The End", "What item from End ships lets you glide?|elytra", "What box does a shulker shell make?|shulker box",
            "How many eyes of ender fill an end portal frame?|12", "What fruit grows in the End?|chorus fruit");
        trivia("Numbers", "How many items are in a full stack?|64", "How many slots are in a double chest?|54",
            "How many slots are in a shulker box?|27", "What is the max level of Fortune?|3");
        trivia("Ocean", "Which water mob plays dead when hurt?|axolotl", "What weapon can drowned drop?|trident",
            "Which mob gives you Dolphin's Grace?|dolphin", "What do turtles drop when they grow up?|scute");
        trivia("Farming", "What do you feed cows to breed them?|wheat", "Which block makes bone meal from scraps?|composter",
            "What do pandas eat?|bamboo", "What tool tills dirt?|hoe");
        trivia("Redstone", "Which block pushes other blocks?|piston", "Which block detects changes?|observer",
            "Which block moves items into chests?|hopper", "What is the max redstone signal strength?|15");
        trivia("Enchanting", "Which enchant repairs using XP?|mending", "Which enchant drops ore blocks themselves?|silk touch",
            "Which enchant lets you walk on water by freezing it?|frost walker", "What is the max level of Sharpness?|5");
        trivia("Survival", "What item saves you from death?|totem of undying", "What do you sleep in?|bed",
            "What item points to your world spawn?|compass", "What liquid stops fall damage?|water");
    }

    private static void trivia(String topic, String... qa) {
        add("Trivia", "Trivia: " + topic, Mechanic.TRIVIA, 45, Style.REEL, List.of(qa));
    }

    private Games() {}
}
