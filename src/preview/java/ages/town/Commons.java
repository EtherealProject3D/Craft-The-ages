package ages.town;

import java.util.*;
import ages.town.Plan.Lot;
import ages.town.Plan.Point;
import static ages.town.Commons.Kind.*;

// Run after the town has reserved every street, house, wing and gate.
// Only the immutable result survives, never the planner or its working sets.
final class Commons {
    enum Kind { STUDY, GLASSHOUSE, WORKSHED, GREEN, FOUNTAIN, WASH, CART, BENCH, FLOWERS, LAMP, GROVE }
    record Place(Kind kind,Lot plot){
        boolean extension(){return kind==STUDY||kind==GLASSHOUSE||kind==WORKSHED;}
    }
    private record Edge(int x,int z,int dx,int dz,int y){}
    private final Plan p;
    private final int limit;
    private final Random rng;
    private final Set<Point> taken;
    private final List<Place> result=new ArrayList<>();
    private final List<Edge> edges=new ArrayList<>();

    static List<Place> plan(Plan p){
        var planner=new Commons(p);
        planner.build();
        p.clearance.addAll(planner.taken);
        return List.copyOf(planner.result);
    }
    private Commons(Plan p){
        this.p=p;
        limit=p.size==District.Size.CITY&&p.layout<16?p.wall()-6:p.radius-1;
        taken=new HashSet<>(p.clearance);
        taken.addAll(p.paving.keySet());
        rng=new Random(p.seed^0x721da539L);
    }
    private boolean free(int x,int z,int y,int slope){
        if(Math.max(Math.abs(x),Math.abs(z))>limit||x*x+z*z<81||taken.contains(new Point(x,z)))return false;
        int h=p.height(x,z);
        return h>=p.sea&&Math.abs(h-y)<=slope;
    }
    private boolean fits(Lot l,int first,int slope){
        for(int v=first;v<=l.depth();v++)for(int u=-l.span();u<=l.span();u++)
            if(!free(l.X(u,v),l.Z(u,v),l.y(),slope))return false;
        return true;
    }
    private void reserve(Kind kind,Lot l,int first){
        result.add(new Place(kind,l));
        for(int v=first;v<=l.depth();v++)for(int u=-l.span();u<=l.span();u++)taken.add(l.point(u,v));
    }
    private void build(){
        for(var s:p.district.sites){
            var l=s.lot();
            if(p.layout>=15)switch(s.use()){
                case BOOKSHOP,TAILOR,JEWELER -> {shopWing(l,STUDY);continue;}
                case APOTHECARY,STORE -> {shopWing(l,GLASSHOUSE);continue;}
                case WAREHOUSE,BREWERY,CARPENTER -> {shopWing(l,WORKSHED);continue;}
                case FARMSTEAD -> {extend(l,GLASSHOUSE,1,5,false);continue;}
                case GRANARY,TANNERY,SAWMILL -> {extend(l,WORKSHED,1,3,false);continue;}
                default -> {}
            }
            switch(s.use()){
                case TOWNHOUSE,MANOR -> extend(l,STUDY,-1,3,true);
                case BOOKSHOP,TAILOR,JEWELER -> extend(l,STUDY,0,3,true);
                case APOTHECARY,STORE -> extend(l,GLASSHOUSE,0,3,true);
                case FARMSTEAD -> extend(l,GLASSHOUSE,0,5,true);
                case GRANARY,CARPENTER -> extend(l,WORKSHED,0,3,true);
                case SAWMILL,TANNERY -> extend(l,WORKSHED,0,4,true);
                case WAREHOUSE,BREWERY -> extend(l,WORKSHED,0,0,true);
                default -> {}
            }
        }
        // The florist and grocer have their service aisle on the hearth
        // side. The opposite side can contain the staircase.
        for(int n:new int[]{4,2}){
            var l=p.lots.get(n);
            if(p.layout>=15){
                shopWing(l,n==4?GLASSHOUSE:WORKSHED);
                continue;
            }
            int side=(l.style()%2==0?1:-1)*(n==4?-1:1);
            extend(l,n==4?GLASSHOUSE:WORKSHED,side,3,false);
        }
        for(var e:p.paving.entrySet()){
            int x=e.getKey().x(),z=e.getKey().z(),y=e.getValue();
            for(var a:District.AXES){
                int nx=x+a[0],nz=z+a[1];
                if(free(nx,nz,y,1))edges.add(new Edge(nx,nz,a[0],a[1],y));
            }
        }
        Collections.shuffle(edges,rng);
        int count=p.district.total();
        for(int i=0;i<1+count/14;i++){
            place(GREEN,3,6,14);
            if(count>=12)place(FOUNTAIN,2,4,19);
            place(WASH,2,3,16);
            place(CART,2,2,12);
        }
        for(int i=0;i<2+count/4;i++){
            place(BENCH,1,1,8);
            place(FLOWERS,1,0,6);
        }
        if(p.layout>=15)for(int i=0;i<1+count/6;i++){
            // Small street orchards use only surplus verge after larger
            // amenities have claimed sites. Never plant across an aisle.
            place(GROVE,2,4,12);
            place(FLOWERS,1,0,5);
        }
        for(int i=0;i<4+count/2;i++)if(!place(LAMP,0,0,10))break;
        // Leave some grass open. Groups of small trees occupy unused ground
        // beyond the street frontage, following the local elevation.
        for(int i=0,n=0;i<420&&n<2+count/3;i++){
            int x=rng.nextInt(-limit,limit+1),z=rng.nextInt(-limit,limit+1);
            var l=new Lot(x,z-2,0,1,2,4,p.height(x,z),rng.nextInt(1000),0,0);
            if(fits(l,0,1)&&spaced(l,GROVE,11)){reserve(GROVE,l,0);n++;}
        }
    }
    // The service lane is at the back. Only the opposite side from the
    // residential stair can take a workshop and its ground-floor passage.
    private void shopWing(Lot l,Kind kind){
        if(!l.joined()&&l.wing()==0)extend(l,kind,-1,2,false);
    }
    // The joining wall is v=0. The first exterior course (v=1) lies
    // inside the parent's own reserved eaves. No adjacent lot can use it.
    private void extend(Lot parent,Kind kind,int preferred,int center,boolean rear){
        int first=preferred==0?(parent.style()%2==0?1:-1):preferred;
        for(int side:new int[]{first,-first,0}){
            if(side==0?!rear:center==0||preferred!=0&&side!=preferred)continue;
            int u=side*parent.span(),v=side==0?parent.depth():center;
            int dx=side==0?parent.dx():parent.dz()*side;
            int dz=side==0?parent.dz():-parent.dx()*side;
            for(int length:new int[]{5,4,3}){
                var l=new Lot(parent.X(u,v),parent.Z(u,v),dx,dz,2,length,parent.y(),parent.style(),0,0);
                if(!fits(l,2,2))continue;
                // The room must connect to a dry, walkable floor even at
                // the edge of a cliff. Its roof stays inside its footprint.
                boolean dry=true;
                for(int j=-2;j<=2;j++){
                    int h=p.height(l.X(j,1),l.Z(j,1));
                    if(h<p.sea||Math.abs(h-l.y())>2||p.paving.containsKey(l.point(j,1)))dry=false;
                }
                if(!dry)continue;
                reserve(kind,l,1);
                return;
            }
        }
    }
    private boolean spaced(Lot l,Kind kind,int separation){
        for(var other:result){
            var t=other.plot;
            int dx=l.x()-t.x(),dz=l.z()-t.z();
            int min=other.kind==kind?separation:kind==LAMP?3:5;
            if(dx*dx+dz*dz<min*min)return false;
        }
        return true;
    }
    private boolean place(Kind kind,int w,int depth,int spacing){
        for(var e:edges){
            if(taken.contains(new Point(e.x,e.z)))continue;
            var l=new Lot(e.x,e.z,e.dx,e.dz,w,depth,e.y,Math.floorMod(e.x*31+e.z,97),0,0);
            if(!fits(l,0,1)||!spaced(l,kind,spacing))continue;
            reserve(kind,l,0);
            return true;
        }
        return false;
    }
}
