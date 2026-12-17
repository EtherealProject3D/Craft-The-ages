package ages.forest;

import java.util.Optional;
import java.util.function.IntUnaryOperator;

/** The stump is the pivot. A rigid trunk rests on the highest support line
 * in the fall lane, then snaps to the block grid for harvesting. */
public record FallPlan(double slope,int length) {
    // Offset the baked model within its block in quarter-block increments.
    public int rise(int step){return Math.floorDiv(quarters(step)+2,4);}
    public int offset(int step){return quarters(step)-4*rise(step);}
    public int pitch(){return Math.min(2,(int)Math.round(Math.abs(slope)*4));}
    private int quarters(int step){return (int)Math.round(slope*step*4);}
    public static Optional<FallPlan> fit(int length,IntUnaryOperator floor){
        double slope=Double.NEGATIVE_INFINITY;
        for(int i=1;i<=length;i++)slope=Math.max(slope,(double)floor.applyAsInt(i)/i);
        if(slope<-.5||slope>.6)return Optional.empty();
        var plan=new FallPlan(slope,length);
        // Avoid bridging a ravine on a single point right at the stump.
        for(int i=2;i<=length;i++)if(plan.rise(i)==floor.applyAsInt(i))return Optional.of(plan);
        return Optional.empty();
    }
}
