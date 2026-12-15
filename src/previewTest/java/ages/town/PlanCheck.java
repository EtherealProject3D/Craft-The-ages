package ages.town;

import java.util.*;

public final class PlanCheck {
    public static void main(String[] args) {
        int accepted = 0, taverns = 0, yards = 0, wings = 0, complete = 0;
        int[] counts=new int[Plan.BUILDINGS+1];
        for (int seed = 0; seed < 500; seed++) {
            var survey = new int[Plan.SIZE * Plan.SIZE];
            for (int i = 0; i < survey.length; i++) {
                int x = i % Plan.SIZE, z = i / Plan.SIZE;
                survey[i] = seed < 200 ? 78 : 78 + (int) (5 * Math.sin((seed + x) / 3.0) + 4 * Math.cos((seed + z) / 3.0));
            }
            var plan = new Plan(survey, seed, 63);
            var restored = new Plan(survey.clone(), seed, 63);
            if (!plan.lots.equals(restored.lots) || !plan.paving.equals(restored.paving))
                throw new AssertionError("Unstable survey " + seed);
            if (plan.lots.size() < 6) continue;
            accepted++;
            counts[Math.min(Plan.BUILDINGS,plan.lots.size())]++;
            var inn = plan.lots.get(0);
            boolean large = inn.span() >= 4 && inn.depth() >= 9;
            boolean yard = plan.lots.get(1).wing() != 0;
            boolean wing = plan.lots.get(3).wing() != 0;
            if (large) taverns++;
            if (yard) yards++;
            if (wing) wings++;
            if (large && yard && wing) complete++;
            var legacy = new Plan(survey.clone(), seed, 63, 2);
            var core = new Plan(survey.clone(), seed, 63, 4);
            if (legacy.lots.stream().anyMatch(l -> l.wing() != 0) || !legacy.paving.equals(core.paving)
                    || !plan.lots.subList(0,core.lots.size()).equals(core.lots)
                    || !plan.paving.entrySet().containsAll(core.paving.entrySet()))
                throw new AssertionError("Changed a saved layout " + seed);
            var queue = new ArrayDeque<Plan.Point>();
            var reached = new HashSet<Plan.Point>();
            queue.add(new Plan.Point(0, 0));
            while (!queue.isEmpty()) {
                var a = queue.remove();
                if (!reached.add(a)) continue;
                for (var b : List.of(new Plan.Point(a.x()+1, a.z()), new Plan.Point(a.x()-1, a.z()),
                        new Plan.Point(a.x(), a.z()+1), new Plan.Point(a.x(), a.z()-1))) {
                    if (plan.paving.containsKey(b) && Math.abs(plan.paving.get(a) - plan.paving.get(b)) <= 1)
                        queue.add(b);
                }
            }
            var footprints = new HashSet<Plan.Point>();
            for (var lot : plan.lots) {
                if (!reached.contains(lot.point(0, -1))) throw new AssertionError("Disconnected lot " + seed);
                if (lot.wing() != 0) {
                    int start = lot.wingStart(lot.equals(plan.lots.get(1)));
                    for (int v = start-1; v <= start+5; v++)
                        for (int u = lot.span()+2; u <= Math.abs(lot.outer())+1; u++) {
                            var p = lot.point(Integer.signum(lot.wing())*u, v);
                            if (plan.paving.containsKey(p) || !plan.clearance.contains(p) ||
                                Math.max(Math.abs(p.x()), Math.abs(p.z())) > Plan.R || !footprints.add(p))
                                throw new AssertionError("Unsafe extension " + seed);
                        }
                }
                for (int u = -lot.span()-1; u <= lot.span()+1; u++) {
                    for (int v = -2; v <= lot.depth()+1; v++) {
                        var point = lot.point(u, v);
                        if (Math.max(Math.abs(point.x()), Math.abs(point.z())) > Plan.R || !footprints.add(point))
                            throw new AssertionError("Clipped or overlapping lot " + seed);
                    }
                }
            }
        }
        System.out.println("Taverns " + taverns + ", yards " + yards + ", wings " + wings + ", all three " + complete);
        System.out.println("Lot counts (14+ grouped) "+Arrays.toString(counts));
        if(counts[Plan.BUILDINGS]<100)throw new AssertionError("Too few full sets of buildings");
        if (complete < 100) throw new AssertionError("Too few complete market towns");
        if (accepted == 0 || !new Plan(new int[Plan.SIZE * Plan.SIZE], 0, 63).lots.isEmpty())
            throw new AssertionError("Invalid site selection");
        System.out.println("Checked 500 surveys, including " + accepted + " complete town plans");
    }
}
