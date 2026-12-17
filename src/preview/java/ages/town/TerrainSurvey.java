package ages.town;

import java.util.Optional;
import java.util.function.IntBinaryOperator;
import static ages.town.District.Size;

/** Read generator heights only. Never request live chunks from structure placement. */
final class TerrainSurvey {
    static Optional<Plan> site(Size target,long seed,int sea,int ceiling,
                               IntBinaryOperator floor,IntBinaryOperator surface){
        // Probe the square before surveying the whole district. A raised lake can
        // be above sea level, so sea level alone is not a dry-ground test.
        int center=floor.applyAsInt(0,0);
        if(center<sea || center+26>ceiling)return Optional.empty();
        for(int z=-5;z<=5;z+=5)for(int x=-5;x<=5;x+=5){
            int ground=floor.applyAsInt(x,z);
            if(ground<sea || Math.abs(center-ground)>3 || surface.applyAsInt(x,z)>ground)
                return Optional.empty();
        }
        int n=width(target);
        int[] survey=new int[n*n];
        for(int j=0;j<n;j++)for(int i=0;i<n;i++)
            survey[j*n+i]=floor.applyAsInt(i*Plan.STEP-target.radius,j*Plan.STEP-target.radius);
        // On a narrow shelf, keep the original settlement seed and center.
        // Crop the same survey instead of querying the generator a second time.
        for(Size size=target;size!=Size.LEGACY;size=smaller(size)){
            int stride=width(size);
            int[] heights=survey;
            if(stride!=n){
                heights=new int[stride*stride];
                int offset=(n-stride)/2;
                for(int row=0;row<stride;row++)
                    System.arraycopy(survey,(row+offset)*n+offset,heights,row*stride,stride);
            }
            var plan=new Plan(heights,seed,sea,13,size);
            if(plan.lots.size()<6 || plan.district==null || !plan.district.viable())continue;
            if(plan.clearance.stream().anyMatch(p->plan.height(p.x(),p.z())+26>ceiling))continue;
            return Optional.of(plan);
        }
        return Optional.empty();
    }

    private static int width(Size size){return 2*size.radius/Plan.STEP+1;}
    private static Size smaller(Size size){
        return switch(size){
            case CITY -> Size.BOROUGH;
            case BOROUGH -> Size.MARKET;
            case MARKET -> Size.VILLAGE;
            case VILLAGE -> Size.HAMLET;
            default -> Size.LEGACY;
        };
    }
}
