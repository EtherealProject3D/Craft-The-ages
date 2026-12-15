package ages.town;

import java.util.*;

public final class PlanCheck {
    public static void main(String[] args) {
        int accepted = 0;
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
                for (int u = -lot.span()-1; u <= lot.span()+1; u++) {
                    for (int v = -1; v <= lot.depth()+1; v++) {
                        var point = lot.point(u, v);
                        if (Math.max(Math.abs(point.x()), Math.abs(point.z())) > Plan.R || !footprints.add(point))
                            throw new AssertionError("Clipped or overlapping lot " + seed);
                    }
                }
            }
        }
        if (accepted == 0 || !new Plan(new int[Plan.SIZE * Plan.SIZE], 0, 63).lots.isEmpty())
            throw new AssertionError("Invalid site selection");
        System.out.println("Checked 500 surveys, including " + accepted + " complete town plans");
    }
}
