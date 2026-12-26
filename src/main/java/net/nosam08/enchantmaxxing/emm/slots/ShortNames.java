package net.nosam08.enchantmaxxing.emm.slots;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Shorter ways to write enchantment names that can still be told apart from each other. */
public final class ShortNames {
    private ShortNames() {}

    /**
     * Two or three letters for each name, no two alike. Words that several of the names share say
     * nothing, so "Bane of Aquatic Mobs" next to "Bane of Illagers" is "Aq" and "Vein Miner" is "VM".
     */
    public static Map<String, String> codes(Collection<String> names) {
        var left = new ArrayList<>(new LinkedHashSet<>(names));
        var shared = shared(left);
        var options = new HashMap<String, List<String>>();
        for (String name : left) options.put(name, spellings(telling(name, shared)));

        var codes = new LinkedHashMap<String, String>();
        var used = new HashSet<String>();
        int most = options.values().stream().mapToInt(List::size).max().orElse(0);
        for (int rank = 0; rank < most && !left.isEmpty(); rank++) {
            // Names that want the same letters all move on to their next spelling, so none gets the unclear one.
            var wanted = new HashMap<String, List<String>>();
            for (String name : left) {
                var spellings = options.get(name);
                if (rank < spellings.size()) wanted.computeIfAbsent(spellings.get(rank), code -> new ArrayList<>()).add(name);
            }
            wanted.forEach((code, wanting) -> {
                if (wanting.size() > 1 || !used.add(code)) return;
                codes.put(wanting.getFirst(), code);
                left.remove(wanting.getFirst());
            });
        }
        for (String name : left) {
            var spellings = options.get(name);
            String code = spellings.stream().filter(used::add).findFirst().orElse(null);
            for (int i = 2; code == null; i++) {
                String numbered = first(spellings.isEmpty() ? name : spellings.getFirst(), 1) + i;
                if (used.add(numbered)) code = numbered;
            }
            codes.put(name, code);
        }
        return codes;
    }

    /**
     * Each name without the first or else the last word it has in common with another one: "Bane of
     * Illagers" is "Illagers" and "Wither Aspect" is "Wither".
     */
    public static Map<String, String> trimmed(Collection<String> names) {
        var starts = new HashMap<String, Integer>();
        var different = new LinkedHashSet<>(names);
        var ends = new HashMap<String, Integer>();
        for (String name : different) {
            String[] words = words(name);
            starts.merge(words[0], 1, Integer::sum);
            ends.merge(words[words.length - 1], 1, Integer::sum);
        }
        var trimmed = new HashMap<String, String>();
        for (String name : different) {
            String[] words = words(name);
            int from = starts.get(words[0]) > 1 ? 1 : 0;
            while (from > 0 && from < words.length - 1 && small(words[from])) from++;
            int to = words.length;
            if (from == 0 && to > 1 && ends.get(words[to - 1]) > 1) to--;
            trimmed.put(name, from < to ? String.join(" ", Arrays.copyOfRange(words, from, to)) : name);
        }
        return trimmed;
    }

    private static String[] words(String name) {
        return name.trim().split("\\s+");
    }

    /** "of", "the" and the like. */
    private static boolean small(String word) {
        return !word.isEmpty() && Character.isLowerCase(word.codePointAt(0));
    }

    private static Set<String> shared(List<String> names) {
        var seen = new HashSet<String>();
        var shared = new HashSet<String>();
        for (String name : names) {
            for (String word : new HashSet<>(List.of(words(name)))) if (!seen.add(word)) shared.add(word);
        }
        return shared;
    }

    private static List<String> telling(String name, Set<String> shared) {
        var all = List.of(words(name));
        var big = all.stream().filter(word -> !small(word)).toList();
        var telling = big.stream().filter(word -> !shared.contains(word)).toList();
        return !telling.isEmpty() ? telling : !big.isEmpty() ? big : all;
    }

    /** Every way to write the words in two or three letters, clearest first. */
    private static List<String> spellings(List<String> words) {
        String a = words.getFirst();
        var out = new LinkedHashSet<String>();
        if (words.size() > 1) out.add((first(a, 1) + first(words.get(1), 1)).toUpperCase(java.util.Locale.ROOT));
        out.add(first(a, 2));
        out.add(first(a, 3));
        if (words.size() > 1) out.add(first(a, 1) + first(words.get(1), 2));
        int length = a.codePointCount(0, a.length());
        for (int i = 2; i < length; i++) {
            int at = a.offsetByCodePoints(0, i);
            out.add(first(a, 1) + a.substring(at, a.offsetByCodePoints(at, 1)));
        }
        out.remove("");
        return List.copyOf(out);
    }

    private static String first(String word, int letters) {
        return word.substring(0, word.offsetByCodePoints(0, Math.min(letters, word.codePointCount(0, word.length()))));
    }
}
