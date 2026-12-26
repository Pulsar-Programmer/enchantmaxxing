package net.nosam08.enchantmaxxing.aom.actors;

import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.nosam08.enchantmaxxing.Tuple;
import net.nosam08.enchantmaxxing.aom.ds.OrderString;
import net.nosam08.enchantmaxxing.aom.ds.SimEnchantment;
import net.nosam08.enchantmaxxing.aom.ds.SimItem;
import net.nosam08.enchantmaxxing.aom.rules.AnvilRules;
import net.nosam08.enchantmaxxing.aom.rules.AnvilRulesConfig;
import net.nosam08.enchantmaxxing.aom.rules.AnvilRulesSolver;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

public class AnvilOrdering {
    /**
     * Cache of solved orders, keyed by a content {@link #signature}. Previously keyed by
     * {@code Tuple<ItemStackKey, EnchantmaxProfile>} — but {@code net.minecraft.util.Tuple} has no
     * {@code equals}/{@code hashCode}, so every lookup missed and the (exponential) solve reran on
     * every menu open. A value-based string key makes it actually hit, and lets the solved order
     * be persisted and reloaded across restarts (see {@link #seed}/{@link #peek}). Concurrent
     * because the background solver thread writes to it while the client thread reads.
     */
    public static ConcurrentHashMap<String, Tuple<String, Integer>> STORE = new ConcurrentHashMap<>();

    /** Deterministic, restart-stable key for an (item, profile) pair: item id + base work
     * penalty + the sorted profile, plus the Labs anvil rules while they're on. The solved
     * cost/order depend only on these. */
    public static String signature(ItemStackKey item, EnchantmaxProfile enchantments){
        var stack = item.inner();
        var pwp_item = stack.get(DataComponents.REPAIR_COST);
        int base_pwp = pwp_item != null ? pwp_item : 0;

        var entries = enchantments.profile.stream()
            .map(AnvilOrdering::serialize_enchantment)
            .sorted()
            .collect(Collectors.joining(","));

        String key = BuiltInRegistries.ITEM.getKey(stack.getItem()) + "|" + base_pwp + "|" + entries;
        return LabsConfig.anvil_rules ? key + "|" + AnvilRulesConfig.key() : key;
    }

    /** Returns the already-solved (order, cost) for this task, or null if not cached yet. */
    public static Tuple<String, Integer> peek(ItemStackKey item, EnchantmaxProfile enchantments){
        return STORE.get(signature(item, enchantments));
    }

    /** Pre-populates the cache with a previously-solved order (used when loading from disk). */
    public static void seed(ItemStackKey item, EnchantmaxProfile enchantments, String order, int cost){
        STORE.put(signature(item, enchantments), new Tuple<>(order, cost));
    }

    /** Background solver thread so a large profile never freezes the client; results land in
     * {@link #STORE} and the menu picks them up on its next tick. Single daemon thread. */
    private static final ExecutorService SOLVER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ftt-aom-solver");
        t.setDaemon(true);
        return t;
    });
    /** Signatures currently being solved off-thread, so the same one is never queued twice. */
    private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();

    /** Returns the solved order if it is already cached, otherwise null (never computes). */
    public static OrderString cached(ItemStackKey item, EnchantmaxProfile enchantments){
        var result = STORE.get(signature(item, enchantments));
        if(result == null) return null;
        return new OrderString(item.inner(), result.getA(), result.getB());
    }

    /** Whether a solve for this task is still running in the background. */
    public static boolean is_loading(ItemStackKey item, EnchantmaxProfile enchantments){
        return PENDING.contains(signature(item, enchantments));
    }

    /**
     * Non-blocking order lookup. Returns the cached order if ready; otherwise kicks off the solve on
     * the background thread and returns null. The pure-int inputs are gathered here on the client
     * thread (safe ItemStack/registry reads) so the worker never touches game state.
     */
    public static OrderString request(ItemStackKey item, EnchantmaxProfile enchantments){
        String key = signature(item, enchantments);
        var result = STORE.get(key);
        if(result != null) return new OrderString(item.inner(), result.getA(), result.getB());

        if(PENDING.add(key)){
            var pwp_item = item.inner().get(DataComponents.REPAIR_COST);
            int base_pwp = pwp_item != null ? pwp_item : 0;
            var e = enchantments.profile.stream()
                .map(SimEnchantment::from_enchantment)
                .collect(Collectors.toCollection(ArrayList::new));
            var rules = LabsConfig.anvil_rules ? AnvilRulesConfig.rules() : null;
            SOLVER.execute(() -> {
                try {
                    STORE.put(key, rules != null ? solve(base_pwp, e, rules) : solve(new SimItem(base_pwp, "OBJ"), e));
                } finally {
                    PENDING.remove(key);
                }
            });
        }
        return null;
    }

    /**
     * Minimum-cost combine order, solved exactly with a subset DP instead of simulating every move.
     *
     * Any combine order is the object plus a few books, where each book is a binary tree of
     * enchantments fused on their own and then applied to the object. Under this cost model:
     * <ul>
     * <li>Applying the k-th book costs the object's k-th work penalty (o, 2o+1, ...) plus the book's
     *     pwp and enchantment costs. So the total is "object penalties for m books" + "each book's own
     *     cost", and the order the books go on never changes the total.</li>
     * <li>Fusing two books costs both pwps plus the sacrifice's enchantment costs, so the lighter
     *     half is always the sacrifice, and a book of height h has pwp 2^h - 1.</li>
     * </ul>
     * So {@code book[h][s]} is the cheapest way to fuse subset s into one book of height at most h
     * (merge costs plus the book's pwp), and {@code part[m][s]} the cheapest split of s into m books.
     * That is about n * 3^n steps on plain int arrays, and it returns the same optimum as the old
     * move-by-move search. Runs off-thread; see {@link #request}.
     */
    public static Tuple<String, Integer> solve(SimItem o, ArrayList<SimEnchantment> e){
        int n = e.size();
        if(n == 0) return new Tuple<>("OBJ", 0);
        int full = (1 << n) - 1, INF = Integer.MAX_VALUE / 4;

        int[] sum = new int[full + 1]; // total enchantment cost of each subset
        for(int s = 1; s <= full; s++) sum[s] = sum[s & (s - 1)] + e.get(Integer.numberOfTrailingZeros(s)).cost;

        // book[h][s]; split[h][s] is the target half used at height h, or 0 if it's the same book as at h-1.
        int[][] book = new int[n][full + 1], split = new int[n][full + 1];
        for(int h = 0; h < n; h++){
            for(int s = 1; s <= full; s++){
                if((s & (s - 1)) == 0) continue; // a single enchantment: nothing to fuse, pwp 0
                if(h == 0){ book[0][s] = INF; continue; }
                book[h][s] = book[h - 1][s];
                if(h >= Integer.bitCount(s)) continue; // k enchantments can't make a book taller than k-1
                int low = s & -s, rest = s ^ low;
                for(int sub = rest; sub > 0; sub = (sub - 1) & rest){ // each unordered split {a, b} once
                    int b = sub, a = s ^ b;
                    int c = book[h - 1][a] + book[h - 1][b] + Math.min(sum[a], sum[b]) + (1 << h) - 1;
                    if(c < book[h][s]){ book[h][s] = c; split[h][s] = sum[a] >= sum[b] ? a : b; }
                }
            }
        }

        // part[m][s]: cheapest split of s into m books; pick[m][s] is the book holding s's lowest enchantment.
        int[][] part = new int[n + 1][full + 1], pick = new int[n + 1][full + 1];
        for(int s = 1; s <= full; s++) part[0][s] = INF;
        for(int m = 1; m <= n; m++){
            for(int s = 1; s <= full; s++){
                part[m][s] = INF;
                int low = s & -s, rest = s ^ low;
                for(int sub = rest; ; sub = (sub - 1) & rest){
                    int p = low | sub, c = book[n - 1][p] + part[m - 1][s ^ p];
                    if(c < part[m][s]){ part[m][s] = c; pick[m][s] = p; }
                    if(sub == 0) break;
                }
            }
        }

        // Fewest books wins ties. obj_cost is the object's work penalty summed over m applications.
        int best = INF, books = 0;
        for(int m = 1, obj = o.pwp, obj_cost = 0; m <= n; m++, obj = adv(obj)){
            obj_cost += obj;
            if(part[m][full] + obj_cost < best){ best = part[m][full] + obj_cost; books = m; }
        }

        var parts = new ArrayList<Integer>();
        for(int m = books, s = full; m > 0; s ^= pick[m][s], m--) parts.add(pick[m][s]);
        // Shortest books first: same cost here, and cheaper in-game, where the object takes the larger pwp.
        parts.sort(java.util.Comparator.comparingInt(p -> height(p, n - 1, split)));
        String order = "OBJ";
        for(int p : parts) order = "(" + order + "," + book_order(p, n - 1, split, e) + ")";
        return new Tuple<>(order, best + sum[full]);
    }

    /** Actual height of the cheapest book on s whose height is at most h. */
    private static int height(int s, int h, int[][] split){
        while(h > 0 && split[h][s] == 0) h--;
        return h;
    }

    /** Writes the cheapest book on s (height at most h) as nested "(target,sacrifice)". */
    private static String book_order(int s, int h, int[][] split, ArrayList<SimEnchantment> e){
        h = height(s, h, split);
        if(h == 0) return e.get(Integer.numberOfTrailingZeros(s)).identifier;
        int a = split[h][s];
        return "(" + book_order(a, h - 1, split, e) + "," + book_order(s ^ a, h - 1, split, e) + ")";
    }

    /** Minimum-cost combine order under these anvil rules (Labs "Anvil Rules"). */
    private static Tuple<String, Integer> solve(int base_pwp, ArrayList<SimEnchantment> e, AnvilRules rules){
        var result = AnvilRulesSolver.solve(base_pwp,
            e.stream().mapToInt(x -> x.cost).toArray(), e.stream().map(x -> x.identifier).toArray(String[]::new), rules);
        return new Tuple<>(result.order(), result.cost());
    }

    /** Advances the PWP of an object. */
    public static Integer adv(Integer x){
        return x * 2 + 1;
    }

    /** Creates a String from the enchantment. */
    public static String serialize_enchantment(EnchantmentInstance entry){
        return entry.enchantment().getRegisteredName() + ";" + entry.level();
    }

    /** Creates an ItemStack from the Enchantment. */
    public static ItemStack deserialize_enchantment(String enchantment) {
        String[] parts = enchantment.split(";");
        if (parts.length != 2) {
            return new ItemStack(Items.ENCHANTED_BOOK);
        }
        
        String enchantmentId = parts[0];
        int level = Integer.parseInt(parts[1]);
        
        Identifier id = Identifier.tryParse(enchantmentId);
        if (id == null) {
            return new ItemStack(Items.ENCHANTED_BOOK);
        }
        
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        
        var enchantmentRegistry = EnchantmaxBuilder.all_enchantments();
        Optional<Holder.Reference<Enchantment>> enchantmentEntry = enchantmentRegistry.get(id);

        book.enchant(enchantmentEntry.get(), level);
        
        return book;
    }



}
