package net.nosam08.enchantmaxxing.emm.stars;

import java.util.ArrayList;
import java.util.List;

import net.nosam08.enchantmaxxing.emm.stars.StarChart.Star;

/** Spreads a group of rivals too big for one page over pages of its own, a whole slot at a time. */
final class PagePacker {
    private PagePacker() {}

    /**
     * Each page starts with the first slot left, then takes the ones that clash most with what is
     * already on it, so that most swaps happen on the page in view.
     *
     * @return for each page, its slots
     */
    static List<List<List<Star>>> pack(List<List<Star>> slots, int pageSize) {
        List<List<Star>> left = new ArrayList<>();
        for (List<Star> slot : slots) left.addAll(cut(slot, pageSize));

        List<List<List<Star>>> pages = new ArrayList<>();
        while (!left.isEmpty()) {
            List<List<Star>> page = new ArrayList<>(List.of(left.removeFirst()));
            int room = pageSize - page.getFirst().size();
            while (true) {
                List<Star> best = null;
                int most = -1;
                for (List<Star> slot : left) {
                    int clashes = slot.size() > room ? -1 : clashes(slot, page);
                    if (clashes > most) {
                        most = clashes;
                        best = slot;
                    }
                }
                if (best == null) break;
                left.remove(best);
                page.add(best);
                room -= best.size();
            }
            pages.add(page);
        }
        return pages;
    }

    /** Even pieces of a slot that doesn't fit a page. */
    private static List<List<Star>> cut(List<Star> slot, int pageSize) {
        int pieces = Math.ceilDiv(slot.size(), pageSize);
        List<List<Star>> out = new ArrayList<>();
        for (int i = 0; i < pieces; i++) out.add(slot.subList(slot.size() * i / pieces, slot.size() * (i + 1) / pieces));
        return out;
    }

    private static int clashes(List<Star> slot, List<List<Star>> page) {
        int count = 0;
        for (Star star : slot) for (List<Star> other : page) for (Star rival : other) if (star.rivals().contains(rival)) count++;
        return count;
    }
}
