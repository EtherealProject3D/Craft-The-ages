package ages.town;

import java.util.*;

// Local coordinates. The same survey is used on both sides of every chunk boundary.
final class Plan {
    static final int R=40, STEP=5, SIZE=2*R/STEP+1;
    record Point(int x,int z){}
    record Lot(int x,int z,int dx,int dz,int span,int depth,int y,int style,int gap){
        int X(int u,int v){return x+u*dz+v*dx;}
        int Z(int u,int v){return z-u*dx+v*dz;}
        Point point(int u,int v){return new Point(X(u,v),Z(u,v));}
    }
    final int[] heights;
    final long seed;
    final int sea,base;
    final Map<Point,Integer> paving=new LinkedHashMap<>();
    final List<Lot> lots=new ArrayList<>();
    final Set<Point> clearance=new HashSet<>();
    private final Set<Point> occupied=new HashSet<>();
    private final Random rng;
    int height(int x,int z){
        int i=Math.clamp(x+R,0,2*R-1),j=Math.clamp(z+R,0,2*R-1);
        int n=i/STEP+j/STEP*SIZE;
        int a=i%STEP,b=j%STEP;
        return Math.round(((heights[n]*(STEP-a)+heights[n+1]*a)*(STEP-b)
            +(heights[n+SIZE]*(STEP-a)+heights[n+SIZE+1]*a)*b)/(float)(STEP*STEP));
    }
    Plan(int[] survey,long seed,int sea){
        this.heights=survey;this.seed=seed;this.sea=sea;
        rng=new Random(seed);
        base=height(0,0);
        if(base<sea||base>275)return;
        for(int x=-7;x<=7;x++)for(int z=-7;z<=7;z++){
            if(x*x+z*z>57)continue;
            if(Math.abs(height(x,z)-base)>3)return;
            paving.put(new Point(x,z),base);
        }
        var candidates=new ArrayList<Lot>();
        int[][] axes={{1,0},{0,1},{-1,0},{0,-1}};
        for(int[] axis:axes)street(axis[0],axis[1],candidates);
        Collections.shuffle(candidates,rng);
        for(var lot:candidates){
            if(!fits(lot))continue;
            lots.add(lot);
            for(int u=-lot.span-1;u<=lot.span+1;u++)
                for(int v=-2;v<=lot.depth+1;v++)occupied.add(lot.point(u,v));
            for(int v=-lot.gap;v<0;v++)for(int u=-1;u<=1;u++)
                paving.putIfAbsent(lot.point(u,v),lot.y);
            if(lots.size()>=13)break;
        }
        for(var point:paving.keySet())for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)
            clearance.add(new Point(point.x+dx,point.z+dz));
        for(var lot:lots)for(int u=-lot.span-2;u<=lot.span+2;u++)
            for(int v=-2;v<=lot.depth+2;v++)clearance.add(lot.point(u,v));
        occupied.clear();
    }
    // Choose a bend every few blocks, favoring gentle grades and dry ground.
    private void street(int dx,int dz,List<Lot> candidates){
        int y=base,shift=0,target=0;
        int left=12+rng.nextInt(6),right=12+rng.nextInt(6);
        for(int d=6;d<=34;d++){
            if(d%5==1){
                double best=Double.MAX_VALUE;
                for(int n=-3;n<=3;n++){
                    int t=shift+n;
                    if(Math.abs(t)>8)continue;
                    int h=height(dx*(d+4)+dz*t,dz*(d+4)-dx*t);
                    double cost=2*Math.abs(h-y)+(h<sea?12:0)+Math.abs(n)*.18+rng.nextDouble()*2.5;
                    if(cost<best){best=cost;target=t;}
                }
            }
            if(d%5!=0)shift+=Integer.compare(target,shift);
            int x=dx*d+dz*shift,z=dz*d-dx*shift,h=height(x,z);
            if(h<sea-1||Math.abs(h-y)>3)break;
            if(d>=8)y+=Integer.compare(h,y);
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)
                paving.putIfAbsent(new Point(x+i,z+j),Math.max(y,sea));
            for(int side:new int[]{-1,1}){
                if(d!=(side<0?left:right))continue;
                int gap=5+rng.nextInt(3),nx=dz*side,nz=-dx*side;
                candidates.add(new Lot(x+nx*gap,z+nz*gap,nx,nz,3+rng.nextInt(2),6+rng.nextInt(4),
                    Math.max(y,sea),rng.nextInt(10000),gap));
                if(side<0)left+=12+rng.nextInt(3);else right+=12+rng.nextInt(3);
            }
        }
    }
    private boolean fits(Lot lot){
        for(int u=-lot.span-2;u<=lot.span+2;u++)for(int v=-2;v<=lot.depth+2;v++){
            var p=lot.point(u,v);
            if(Math.max(Math.abs(p.x),Math.abs(p.z))>R||occupied.contains(p)||paving.containsKey(p))return false;
            int h=height(p.x,p.z);
            if(h<sea-1||h>lot.y+2||h<lot.y-4)return false;
        }
        for(int v=-lot.gap;v<0;v++)for(int u=-1;u<=1;u++){
            var p=lot.point(u,v);
            if(occupied.contains(p)||Math.abs(paving.getOrDefault(p,lot.y)-lot.y)>1)return false;
        }
        return true;
    }
}
