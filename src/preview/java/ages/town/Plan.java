package ages.town;

import java.util.*;

// Local coordinates. The same survey is used on both sides of every chunk boundary.
final class Plan {
    static final int R=40, STEP=5, SIZE=2*R/STEP+1;
    record Point(int x,int z){}
    record Lot(int x,int z,int dx,int dz,int span,int depth,int y,int style,int gap,int wing){
        // Signed width of a side extension, measured outwards from the shared wall.
        boolean joined(){return style>=10000&&style<20000;}
        int outer(){return Integer.signum(wing)*(span+Math.abs(wing));}
        int wingStart(boolean smithy){return smithy?0:depth-4;}
        Lot expanded(int width,int length,int extension){
            return new Lot(x,z,dx,dz,width,length,y,style,gap,extension);
        }
        int X(int u,int v){return x+u*dz+v*dx;}
        int Z(int u,int v){return z-u*dx+v*dz;}
        Point point(int u,int v){return new Point(X(u,v),Z(u,v));}
    }
    final int[] heights;
    final long seed;
    final int sea,base,layout;
    boolean hasHeadsman(){
        return size==District.Size.CITY||size.ordinal()>=District.Size.MARKET.ordinal()&&(seed&1)==0;
    }
    final District.Size size;
    final int radius;
    District district;
    static final int TAVERN_REVISION=17;
    static final int TAPROOM_REVISION=18;
    static final int WORKSHOP_REVISION=19;
    static final int ALEHOUSE_REVISION=20;
    static final int CURRENT=ALEHOUSE_REVISION;
    // Stable floorplans across chunk seams. Each size on the exhibition tour
    // opens on a different theme and no venue repeats within a settlement.
    int pub(Lot lot){
        int index=taverns.indexOf(lot);
        return index<0||layout<16?-1:Math.floorMod(seed+size.ordinal()-2+2*index,5);
    }
    // B1 turns its supper table lengthwise. Leave an aisle between it and the games.
    boolean longTrestle(Lot l){return layout>=TAVERN_REVISION&&l.depth()==11&&pub(l)==0;}
    boolean grandStone(Lot l){return layout>=TAPROOM_REVISION&&l.depth()==14&&pub(l)==2;}
    boolean refittedAlehouse(Lot l){return layout>=ALEHOUSE_REVISION&&pub(l)==0;}
    int[] boards(Lot l){
        if(longTrestle(l))return new int[]{3,5};
        if(grandStone(l))return new int[]{3,4,6};
        if(layout>=WORKSHOP_REVISION){
            int theme=pub(l);
            if(theme==3||theme==4&&l.depth()>8){
                if(l.depth()==14)return new int[]{3,4,6,7,9};
                if(theme==4)return new int[]{3,6,7};
                return l.depth()==11?new int[]{3,4,6,7}:new int[]{3,4,6};
            }
        }
        return l.depth()>=14?new int[]{3,6,9}:new int[]{3,6};
    }
    int board(Lot l,int v){
        // Earlier merchant and garden taverns retain their offset booth.
        return layout<TAPROOM_REVISION&&v==6&&l.depth()>=11&&(pub(l)==1||pub(l)==4)?-4:-3;
    }
    int[] stools(Lot l){
        if(refittedAlehouse(l))return switch(l.depth()){
            case 8 -> new int[]{2,4,6};
            case 11 -> new int[]{2,4,6,8};
            default -> new int[]{3,5,7,9};
        };
        return l.depth()<=8?new int[]{3,5}:new int[]{3,5,7};
    }
    static final int INNER_WALL=53;
    int wall(){return layout>=15?INNER_WALL:District.WALL;}
    final List<Lot> inns=new ArrayList<>(),taverns=new ArrayList<>(),arcade=new ArrayList<>();
    List<Commons.Place> extras=List.of();
    final Map<Point,Integer> paving=new LinkedHashMap<>();
    // A positive rise is placed on the lower tile. Preserve the flat landing by each door.
    record Rise(int dx,int dz,boolean stair){}
    final Map<Point,Rise> rises=new HashMap<>();
    final List<Lot> lots=new ArrayList<>();
    final Set<Point> clearance=new HashSet<>();
    private final Set<Point> occupied=new HashSet<>();
    private final Random rng;
    int height(int x,int z){
        // Preserve the edge interpolation of the original central survey.
        int limit=Math.max(Math.abs(x),Math.abs(z))<=R?R:radius;
        int i=Math.clamp(x+limit,0,2*limit-1)+radius-limit;
        int j=Math.clamp(z+limit,0,2*limit-1)+radius-limit;
        int stride=2*radius/STEP+1;
        int n=i/STEP+j/STEP*stride;
        int a=i%STEP,b=j%STEP;
        return Math.round(((heights[n]*(STEP-a)+heights[n+1]*a)*(STEP-b)
            +(heights[n+stride]*(STEP-a)+heights[n+stride+1]*a)*b)/(float)(STEP*STEP));
    }
    Plan(int[] survey,long seed,int sea){
        this(survey,seed,sea,5);
    }
    Plan(int[] survey,long seed,int sea,int layout){
        this(survey,seed,sea,layout,District.Size.LEGACY);
    }
    // Only the isolated Creative workshops use a one-building survey.
    private int innIndex=-1;
    private boolean restaurant;
    boolean restaurant(){return restaurant;}
    boolean innWorkshop(){return innIndex>=0;}
    int innIndex(){return innIndex;}
    Plan(Lot tavern,long seed,int layout){
        this(tavern,seed,layout,-1);
    }
    static Plan workshopInn(Lot lot,int index,int layout,boolean restaurant){
        var survey=new Plan(lot,index,layout,index);
        survey.restaurant=restaurant;
        return survey;
    }
    private Plan(Lot lot,long seed,int layout,int index){
        size=District.Size.HAMLET;radius=size.radius;
        base=lot.y();sea=base-3;
        heights=new int[SIZE*SIZE];Arrays.fill(heights,base);
        this.layout=layout;this.seed=seed;rng=new Random(seed);
        innIndex=index;
        if(innWorkshop())lots.add(lot);
        else taverns.add(lot);
        int street=innWorkshop()?-11:-10;
        for(int u=-16;u<=16;u++)for(int v=street-1;v<=street+1;v++)paving.put(lot.point(u,v),base);
        district=new District(this);
    }
    boolean tavernWorkshop(){return lots.isEmpty()&&taverns.size()==1;}
    Plan(int[] survey,long seed,int sea,int layout,District.Size size){
        this.size=size;
        radius=size.radius;
        this.layout=layout;
        this.heights=survey;this.seed=seed;this.sea=sea;
        rng=new Random(seed);
        base=height(0,0);
        // Layout 13 checks roof clearance against the preset's build limit during the survey.
        if(base<sea||(layout<13&&base>275))return;
        for(int x=-7;x<=7;x++)for(int z=-7;z<=7;z++){
            if(x*x+z*z>57)continue;
            if(Math.abs(height(x,z)-base)>3)return;
            paving.put(new Point(x,z),base);
        }
        var candidates=new ArrayList<Lot>();
        int[][] axes={{1,0},{0,1},{-1,0},{0,-1}};
        for(int[] axis:axes)street(axis[0],axis[1],candidates);
        var frontage=new ArrayList<Lot>();
        if(layout>=15&&size.ordinal()>=District.Size.MARKET.ordinal()){
            int arm=Math.floorMod(seed,4);
            for(int i=0;i<4&&frontage.isEmpty();i++){
                int[] axis=axes[(arm+i)%4];
                if(arcade(frontage,axis[0],axis[1],1)&&size.ordinal()>=District.Size.BOROUGH.ordinal())
                    arcade(arcade,axis[0],axis[1],-1);
            }
        }
        // A borough has no gate planner. Continue two through streets past
        // the dense centre so a house cannot strand the entire outer district.
        if(layout>=15&&size==District.Size.BOROUGH)for(var axis:axes){
            int y=paving.getOrDefault(new Point(axis[0]*31,axis[1]*31),base);
            for(int d=32;d<=51;d++){
                int h=height(axis[0]*d,axis[1]*d);
                if(h<sea||Math.abs(h-y)>1)break;
                for(int u=-1;u<=1;u++)paving.putIfAbsent(new Point(axis[0]*d+axis[1]*u,axis[1]*d-axis[0]*u),h);
                y=h;
            }
        }
        Collections.shuffle(candidates,rng);
        for(var lot:candidates){
            if(!fits(lot)){
                if(layout<14)continue;
                // Lift the floor on an uphill lot, keeping the street below the landing.
                lot=new Lot(lot.x,lot.z,lot.dx,lot.dz,lot.span,lot.depth,lot.y+1,lot.style,lot.gap,lot.wing);
                if(!fits(lot))continue;
            }
            lots.add(lot);
            for(int u=-lot.span-1;u<=lot.span+1;u++)
                for(int v=-2;v<=lot.depth+1;v++)occupied.add(lot.point(u,v));
            for(int v=-lot.gap;v<0;v++)for(int u=-1;u<=1;u++)
                paving.putIfAbsent(lot.point(u,v),layout>=14&&v< -1?Math.clamp(height(lot.X(u,v),lot.Z(u,v)),Math.max(sea,lot.y-1),lot.y):lot.y);
            if(lots.size()+frontage.size()>=Math.min(13,size.core))break;
        }
        // Keep the old survey and road sequence, including in previously saved starts.
        if(layout>=3&&lots.size()>=6){
            expandBuildings();
            if(!frontage.isEmpty()){
                lots.add(2,frontage.get(0));
                Collections.swap(lots,3,4);
                lots.add(4,frontage.get(1));
                lots.add(5,frontage.get(2));
            }
            if(layout>=5)infill();
            if(layout>=8)district=new District(this,occupied);
            clearance.addAll(occupied);
            if(layout>=12&&district.viable()){
                var reserved=new HashSet<>(clearance);
                extras=Commons.plan(this);
                growHomesteads();
                // Small decorative objects can give way to an approach lane.
                // Keep gardens, fountains, house wings and all existing deeds.
                for(var feature:extras)if(feature.extension()||feature.kind()==Commons.Kind.GREEN||feature.kind()==Commons.Kind.FOUNTAIN){
                    var l=feature.plot();
                    for(int u=-l.span();u<=l.span();u++)for(int v=0;v<=l.depth();v++)reserved.add(l.point(u,v));
                }
                for(var s:district.sites)if(s.use()==District.Use.PLOT){
                    var l=s.lot();
                    for(int u=-l.span()-1;u<=l.span()+1;u++)for(int v=-2;v<=l.depth()+1;v++)reserved.add(l.point(u,v));
                }
                clearance.clear();clearance.addAll(reserved);
                district.expand();
                extras=extras.stream().filter(f->{
                    if(f.extension()||f.kind()==Commons.Kind.GREEN||f.kind()==Commons.Kind.FOUNTAIN)return true;
                    var l=f.plot();
                    for(int u=-l.span();u<=l.span();u++)for(int v=0;v<=l.depth();v++)
                        if(clearance.contains(l.point(u,v))||paving.containsKey(l.point(u,v)))return false;
                    return true;
                }).toList();
                for(var f:extras){
                    var l=f.plot();
                    for(int u=-l.span();u<=l.span();u++)for(int v=0;v<=l.depth();v++)clearance.add(l.point(u,v));
                }
            }else{
                if(layout>=10&&district.viable())extras=Commons.plan(this);
                if(layout>=11&&district.viable())growHomesteads();
            }
        }
        for(var point:paving.keySet())for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)
            clearance.add(new Point(point.x+dx,point.z+dz));
        for(var lot:lots)for(int u=-lot.span-2;u<=lot.span+2;u++)
            for(int v=-2;v<=lot.depth+2;v++)clearance.add(lot.point(u,v));
        if(layout>=14&&district!=null&&district.viable())grade();
        occupied.clear();
    }
    private void grade(){
        Set<Point> landings=new HashSet<>();
        for(var l:lots)landing(l,landings);
        for(var l:inns)landing(l,landings);
        for(var l:taverns)landing(l,landings);
        for(var s:district.sites)landing(s.lot(),landings);
        for(var l:district.projects)landing(l,landings);
        for(var g:district.gates)for(int u=-2;u<=2;u++)for(int d=wall()-4;d<=wall()+5;d++)
            landings.add(new Point(g.dx()*d+g.dz()*(g.shift()+u),g.dz()*d-g.dx()*(g.shift()+u)));
        for(var pt:paving.keySet())if(pt.x*pt.x+pt.z*pt.z<=32)landings.add(pt);
        // Lower raised shoulders and fit gentle rises without severing a walkable link.
        for(int pass=0;pass<3;pass++)for(var e:paving.entrySet()){
            var pt=e.getKey();
            if(landings.contains(pt))continue;
            int y=e.getValue(),h=Math.max(sea,height(pt.x,pt.z));
            if(y==h||Math.abs(h-y)>2)continue;
            int next=y+Integer.compare(h,y);
            boolean fits=true;
            for(var axis:District.AXES){
                var n=paving.get(new Point(pt.x+axis[0],pt.z+axis[1]));
                if(n!=null&&Math.abs(n-next)>1){fits=false;break;}
            }
            if(fits)e.setValue(next);
        }
        // A flat threshold cannot itself carry a step. Grade its immediate neighbours
        // first, then propagate a one-block maximum rise down each connecting lane.
        var pending=new ArrayDeque<>(paving.keySet());
        while(!pending.isEmpty()){
            var pt=pending.removeFirst();
            int limit=paving.get(pt)+(landings.contains(pt)?0:1);
            for(var axis:District.AXES){
                var n=new Point(pt.x+axis[0],pt.z+axis[1]);
                if(paving.getOrDefault(n,limit)>limit&&!landings.contains(n)){
                    paving.put(n,limit);
                    pending.addLast(n);
                }
            }
        }
        for(var e:paving.entrySet()){
            var pt=e.getKey();
            if(landings.contains(pt))continue;
            int y=e.getValue(),dx=0,dz=0,count=0;
            boolean steep=false;
            for(var axis:District.AXES){
                int a=axis[0],b=axis[1];
                int n=paving.getOrDefault(new Point(pt.x+a,pt.z+b),y);
                if(n<y)steep=true;
                if(n==y+1){
                    if(landings.contains(new Point(pt.x+a,pt.z+b)))steep=true;
                    count++;dx=a;dz=b;
                    if(paving.getOrDefault(new Point(pt.x+2*a,pt.z+2*b),n)>n)steep=true;
                }
            }
            if(count>0)rises.put(pt,new Rise(dx,dz,steep&&count==1));
        }
    }
    private void landing(Lot l,Set<Point> fixed){
        for(int u=-1;u<=1;u++){
            Point pt=l.point(u,-1);
            if(paving.containsKey(pt)){paving.put(pt,l.y);if(u==0)fixed.add(pt);}
        }
    }
    // Expand into leftover terrain only, after all streets and buildings have
    // been reserved. Existing survey coordinates and deed numbers never move.
    private void growHomesteads(){
        for(int i=0;i<district.sites.size();i++){
            var site=district.sites.get(i);
            if(site.use()!=District.Use.PLOT)continue;
            var old=site.lot();
            int best=0;
            Lot choice=old;
            int maxWidth=layout>=16?Math.min(7,old.span()+old.style()%2):6;
            int maxDepth=layout>=16?Math.min(14,old.depth()+old.style()%3):12;
            for(int width=old.span();width<=maxWidth;width++)for(int depth=old.depth();depth<=maxDepth;depth++){
                int area=(2*width+1)*(depth+1);
                if(area<=best)continue;
                boolean safe=true;
                for(int u=-width-1;u<=width+1&&safe;u++)for(int v=-2;v<=depth+1;v++){
                    if(Math.abs(u)<=old.span()+1&&v<=old.depth()+1)continue;
                    Point pt=old.point(u,v);
                    if(Math.max(Math.abs(pt.x),Math.abs(pt.z))>=radius||clearance.contains(pt)||paving.containsKey(pt)
                        ||Math.abs(height(pt.x,pt.z)-old.y())>2||height(pt.x,pt.z)<sea){safe=false;break;}
                }
                if(safe){choice=old.expanded(width,depth,0);best=area;}
            }
            district.sites.set(i,new District.Site(site.use(),choice,site.variant()));
            for(int u=-choice.span()-1;u<=choice.span()+1;u++)for(int v=-2;v<=choice.depth()+1;v++)
                clearance.add(choice.point(u,v));
        }
    }
    // Keep the original six households and roads. Find space for the remaining
    // trades along short side streets, keeping the road grade to one block.
    static final int BUILDINGS=14;
    private void infill(){
        if(lots.size()>=size.core)return;
        var candidates=new ArrayList<Lot>();
        for(int[] dir:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            int dx=dir[0],dz=dir[1];
            for(var start:paving.keySet()){
                if(paving.containsKey(new Point(start.x+dx,start.z+dz)))continue;
                int y=paving.get(start);
                for(int gap=1;gap<=19;gap++){
                    int x=start.x+dx*gap,z=start.z+dz*gap;
                    if(Math.max(Math.abs(x),Math.abs(z))>R-4)break;
                    int h=height(x,z);
                    if(h<sea-1||Math.abs(h-y)>2||occupied.contains(new Point(x,z)))break;
                    y=Math.max(sea,y+Integer.compare(h,y));
                    if(gap<3||gap%2==0)continue;
                    var l=new Lot(x,z,dx,dz,3,7,y,rng.nextInt(10000),gap,0);
                    if(Math.abs(l.X(0,8))<=R&&Math.abs(l.Z(0,8))<=R)candidates.add(l);
                }
            }
        }
        // Favor short lanes. Shuffle ties so the trades aren't always on one side.
        Collections.shuffle(candidates,rng);
        candidates.sort(Comparator.comparingInt(Lot::gap));
        for(var l:candidates){
            if(lots.size()>=size.core)break;
            if(!available(l,0,0)||!available(l,0,4)||!available(l,0,7))continue;
            if(!infillFits(l))continue;
            lots.add(l);
            for(int v=-2;v<=l.depth+1;v++)for(int u=-4;u<=4;u++)occupied.add(l.point(u,v));
            lane(l,true);
        }
    }

    private boolean infillFits(Lot l){
        for(int v=-2;v<=l.depth+1;v++)for(int u=-4;u<=4;u++){
            if(!available(l,u,v))return false;
        }
        return lane(l,false);
    }

    private boolean lane(Lot l,boolean build){
        int y=paving.get(l.point(0,-l.gap));
        for(int v=1-l.gap;v<0;v++){
            int next=v>=-2?l.y:Math.max(sea,y+Integer.compare(height(l.X(0,v),l.Z(0,v)),y));
            if(Math.abs(next-y)>1)return false;
            y=next;
            int left=layout>=14&&l.gap>=5&&v< -2?0:-1;
            for(int u=left;u<=1;u++){
                var p=l.point(u,v);
                if(build)paving.putIfAbsent(p,y);
                else if(occupied.contains(p)||paving.getOrDefault(p,y)!=y
                    ||height(p.x,p.z)<sea-1||Math.abs(height(p.x,p.z)-y)>3)return false;
            }
        }
        return true;
    }

    // Only claim additional space after all original lots and access paths are reserved.
    // The tavern, smithy and winged house occupy slots 0, 1 and 3 respectively.
    private void expandBuildings(){
        for(int slot:new int[]{0,1,3}){
            int winner=-1,best=Integer.MIN_VALUE;
            Lot choice=null;
            for(int i=slot==3?2:slot;i<lots.size();i++){
                var l=lots.get(i);
                if(slot==0){
                    for(int w=5;w>=4;w--)for(int d=11;d>=9;d--){
                        var option=l.expanded(w,d,0);
                        int score=(2*w+1)*(d+1)*10-l.x*l.x/8-l.z*l.z/8;
                        if(score>best&&canExpand(l,option,false)){
                            best=score;winner=i;choice=option;
                        }
                    }
                }else{
                    boolean forge=slot==1;
                    for(int side:new int[]{1,-1})for(int width=forge?5:6;width>=4;width--){
                        var option=l.expanded(l.span,forge?l.depth:Math.max(8,l.depth),side*width);
                        int score=width*100+(forge?0:l.depth*10)-(l.x*l.x+l.z*l.z)/16;
                        if(score>best&&canExpand(l,option,forge)){
                            best=score;winner=i;choice=option;
                        }
                    }
                }
            }
            if(choice==null)continue;
            Collections.swap(lots,slot,winner);
            lots.set(slot,choice);
            for(int v=-2;v<=choice.depth+1;v++)for(int u=-choice.span-1;u<=choice.span+1;u++)
                occupied.add(choice.point(u,v));
            if(choice.wing!=0){
                int first=choice.wingStart(slot==1);
                for(int v=first-1;v<=first+5;v++)for(int u=choice.span+1;u<=Math.abs(choice.outer())+1;u++)
                    occupied.add(choice.point(Integer.signum(choice.wing)*u,v));
            }
        }
    }
    private boolean canExpand(Lot original,Lot option,boolean forge){
        for(int v=-2;v<=option.depth+1;v++)for(int u=-option.span-1;u<=option.span+1;u++){
            if(Math.abs(u)<=original.span+1&&v<=original.depth+1)continue;
            if(!available(option,u,v))return false;
        }
        if(option.wing!=0){
            int first=option.wingStart(forge);
            for(int v=first-1;v<=first+5;v++)for(int u=option.span+2;u<=Math.abs(option.outer())+1;u++)
                if(!available(option,Integer.signum(option.wing)*u,v))return false;
        }
        return true;
    }
    private boolean available(Lot lot,int u,int v){
        var p=lot.point(u,v);
        if(Math.max(Math.abs(p.x),Math.abs(p.z))>R||occupied.contains(p)||paving.containsKey(p))return false;
        int y=height(p.x,p.z);
        return y>=sea-1&&y>=lot.y-4&&y<=lot.y+(layout>=14?1:2);
    }

    // Survey the whole terrace before claiming it. Neighbours share one masonry
    // party wall. Two side passages connect the public walk to a rear court.
    private boolean arcade(List<Lot> into,int dx,int dz,int side){
        int facingX=dz*side,facingZ=-dx*side;
        int y=Math.max(sea,height(dx*19+facingX*6,dz*19+facingZ*6));
        for(int a=5;a<=33;a++)for(int b=3;b<=19;b++){
            int x=dx*a+facingX*b,z=dz*a+facingZ*b,h=height(x,z);
            if(h<sea||h>y+1||h<y-2||occupied.contains(new Point(x,z)))return false;
            if(b==3&&Math.abs(paving.getOrDefault(new Point(x-facingX,z-facingZ),y)-y)>1)return false;
        }
        for(int a=5;a<=33;a++)for(int b=3;b<=19;b++){
            var q=new Point(dx*a+facingX*b,dz*a+facingZ*b);
            occupied.add(q);
            if(b<5||b>=15||a<7||a>31)paving.putIfAbsent(q,y);
        }
        for(int a:new int[]{11,19,27})into.add(new Lot(dx*a+facingX*5,dz*a+facingZ*5,
            facingX,facingZ,4,9,y,10000+rng.nextInt(10000),5,0));
        return true;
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
            if(layout>=15&&size.ordinal()>=District.Size.MARKET.ordinal()&&d<32)target=0;
            if(d%5!=0)shift+=Integer.compare(target,shift);
            int x=dx*d+dz*shift,z=dz*d-dx*shift,h=height(x,z);
            if(h<sea-1||Math.abs(h-y)>3)break;
            if(d>=8)y+=Integer.compare(h,y);
            int width=layout>=14&&size.ordinal()>=District.Size.VILLAGE.ordinal()?2:1;
            for(int i=-width;i<=width;i++)for(int j=-width;j<=width;j++)
                if(Math.abs(i*dx+j*dz)<=1&&(layout<14||size!=District.Size.VILLAGE||i*dz-j*dx<2))
                    paving.putIfAbsent(new Point(x+i,z+j),Math.max(y,sea));
            for(int side:new int[]{-1,1}){
                if(d!=(side<0?left:right))continue;
                int gap=5+rng.nextInt(3),nx=dz*side,nz=-dx*side;
                candidates.add(new Lot(x+nx*gap,z+nz*gap,nx,nz,3+rng.nextInt(2),6+rng.nextInt(4),
                    Math.max(y,sea),rng.nextInt(10000),gap,0));
                if(side<0)left+=12+rng.nextInt(3);else right+=12+rng.nextInt(3);
            }
        }
    }
    private boolean fits(Lot lot){
        for(int u=-lot.span-2;u<=lot.span+2;u++)for(int v=-2;v<=lot.depth+2;v++){
            var p=lot.point(u,v);
            if(Math.max(Math.abs(p.x),Math.abs(p.z))>R||occupied.contains(p)||paving.containsKey(p))return false;
            int h=height(p.x,p.z);
            if(h<sea-1||h>lot.y+(layout>=14?1:2)||h<lot.y-4)return false;
        }
        for(int v=-lot.gap;v<0;v++)for(int u=-1;u<=1;u++){
            var p=lot.point(u,v);
            if(occupied.contains(p)||Math.abs(paving.getOrDefault(p,lot.y)-lot.y)>1)return false;
        }
        return true;
    }
}
