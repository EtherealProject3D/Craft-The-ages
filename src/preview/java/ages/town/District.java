package ages.town;

import java.util.*;
import ages.town.Plan.Lot;
import ages.town.Plan.Point;

// The original core is laid out first. A flood from its roads finds buildable
// frontages and the shortest walk back to a street. No live chunks are read.
final class District {
    enum Size {
        LEGACY(40,15,0,0), HAMLET(40,6,6,6), VILLAGE(40,9,12,8),
        MARKET(50,15,21,15), BOROUGH(65,15,32,26), CITY(75,15,44,41);
        final int radius,core,target,min;
        Size(int radius,int core,int target,int min){
            this.radius=radius;this.core=core;this.target=target;this.min=min;
        }
        static Size choose(long squared,long seed){
            int roll=Math.floorMod(seed,5);
            if(squared>=5000L*5000&&roll!=0)return CITY;
            if(squared>=3400L*3400&&roll!=3)return BOROUGH;
            if(squared>=2600L*2600)return MARKET;
            return switch(Math.floorMod(seed,8)){
                case 1,2,3 -> HAMLET;
                case 0,6 -> MARKET;
                default -> VILLAGE;
            };
        }
    }
    enum Use {
        STORE, CARPENTER, TANNERY, TAILOR, APOTHECARY, JEWELER, BOOKSHOP, WAREHOUSE,
        COOP, GRANARY, BREWERY, FISHERY, WATERMILL, SAWMILL,
        COURT, BOUNTY, TREASURY, BARRACKS, CEMETERY, LIBRARY, TOWNHOUSE, MANOR, FARMSTEAD, PLOT;
        boolean wet(){return this==FISHERY||this==WATERMILL;}
        int width(){
            return switch(this){
                case MANOR -> 5;
                case COURT, LIBRARY, WAREHOUSE, FARMSTEAD, WATERMILL, BARRACKS -> 4;
                default -> 3;
            };
        }
    }
    enum Roof { GABLE, DORMER, STEPPED, HIP, BATTLEMENT }
    record Site(Use use,Lot lot,int variant){
        Roof roof(){
            return switch(use){
                case COURT,WAREHOUSE,BOOKSHOP -> Roof.STEPPED;
                case TREASURY -> Roof.BATTLEMENT;
                case BARRACKS,MANOR,TANNERY -> Roof.HIP;
                case LIBRARY,WATERMILL,SAWMILL -> Roof.DORMER;
                case COOP,FISHERY -> variant%2==0?Roof.HIP:Roof.GABLE;
                case CARPENTER,BREWERY,APOTHECARY -> variant%2==0?Roof.DORMER:Roof.GABLE;
                case JEWELER,BOUNTY -> variant%2==0?Roof.STEPPED:Roof.GABLE;
                case TOWNHOUSE -> switch(variant){
                    case 0 -> Roof.GABLE;
                    case 1 -> Roof.DORMER;
                    case 2 -> Roof.STEPPED;
                    default -> Roof.HIP;
                };
                case STORE,TAILOR,FARMSTEAD -> variant%2==0?Roof.GABLE:Roof.DORMER;
                default -> Roof.GABLE;
            };
        }
    }
    record Gate(int dx,int dz,int shift,int y){}
    static final int WALL=69;
    static final int[][] AXES={{1,0},{0,1},{-1,0},{0,-1}};
    final List<Site> sites=new ArrayList<>();
    final List<Gate> gates=new ArrayList<>();
    private final Plan p;
    District(Plan plan){p=plan;} // A hand-planned workshop has no surrounding district.
    District(Plan plan,Set<Point> reserved){
        this(plan);
        if(p.layout>=15||p.size!=Size.HAMLET)new Planner(reserved,false);
    }
    final List<Lot> gardens=new ArrayList<>(),projects=new ArrayList<>();
    int initialPlots(){
        return switch(p.size){case HAMLET->1;case VILLAGE->2;case MARKET->3;case BOROUGH->5;case CITY->7;default->0;};
    }
    void expand(){new Planner(p.clearance,true);}
    int total(){return Math.min(p.lots.size(),Plan.BUILDINGS)+sites.size();}
    boolean viable(){return total()>=p.size.min&&(p.size!=Size.CITY||gates.size()>=2);}

    // Discard the flood grids when planning finishes. Saved pieces only need
    // the resulting streets and sites, even when hundreds of chunks are loaded.
    private final class Planner {
        private final int WALL=p.wall();
        private final int r,stride;
        private final int[] land,road,prev,queue,dist,dirs;
        private final boolean[] taken,blocked;
        private final Random random;
        private int count;
        private final boolean expansion;

        Planner(Set<Point> reserved,boolean expansion){
            this.expansion=expansion;
            r=p.radius;stride=2*r+1;
            int area=stride*stride;
            land=new int[area];road=new int[area];prev=new int[area];queue=new int[area];dist=new int[area];
            taken=new boolean[area];blocked=new boolean[area];
            dirs=new int[]{1,stride,-1,-stride};
            random=new Random(p.seed^0x563891L);
            for(int i=0;i<area;i++)land[i]=p.height(x(i),z(i));
            for(var pt:reserved)if(!expansion||!p.paving.containsKey(pt))reserve(at(pt.x(),pt.z()));
            p.paving.forEach((pt,y)->road[at(pt.x(),pt.z())]=y);
            if(expansion){System.arraycopy(taken,0,blocked,0,area);grow();return;}
            if(p.size==Size.CITY){
                for(var axis:AXES)gate(axis[0],axis[1]);
                if(p.layout>=16){
                    for(var g:gates)greenRoad(g);
                }else for(int i=-WALL-3;i<=WALL+3;i++)for(int j=WALL-3;j<=WALL+3;j++)
                    for(var axis:AXES)p.clearance.add(new Point(axis[0]*j+axis[1]*i,axis[1]*j-axis[0]*i));
            }
            var uses=new ArrayList<>(List.of(Use.STORE,Use.FARMSTEAD,Use.COOP,Use.PLOT,Use.TOWNHOUSE,
                Use.CARPENTER,Use.TAILOR,Use.FISHERY,Use.GRANARY,Use.BREWERY,Use.CEMETERY,Use.LIBRARY,
                Use.WATERMILL,Use.APOTHECARY,Use.SAWMILL,Use.TANNERY,Use.WAREHOUSE,Use.COURT,
                Use.BOUNTY,Use.MANOR,Use.BARRACKS,Use.TREASURY,Use.BOOKSHOP,Use.JEWELER));
            if(p.layout>=15){
                Use[] row={Use.TAILOR,Use.APOTHECARY,Use.BOOKSHOP};
                for(int i=0;i<p.arcade.size();i++){
                    sites.add(new Site(row[i],p.arcade.get(i),i));
                    uses.remove(row[i]);
                }
                int pubs=switch(p.size){case CITY->3;case MARKET,BOROUGH->2;default->1;};
                for(int i=0;i<pubs;i++)venue(p.taverns);
                if(p.size==Size.CITY||p.size==Size.BOROUGH)venue(p.inns);
                if(p.size==Size.CITY&&p.layout==15){
                    for(var gate:gates)outskirts(gate);
                    if(sites.stream().anyMatch(s->s.use()==Use.PLOT))uses.remove(Use.PLOT);
                }
            }
            // A village keeps a food producer. Larger places also get trades
            // selected by seed, so the same size does not imply the same shops.
            if(p.size==Size.MARKET||p.size==Size.BOROUGH)Collections.shuffle(uses.subList(2,uses.size()),random);
            int target=p.size.target;
            if(p.layout>=16){
                // Homes and plots interleave on the outer lanes, including in a hamlet.
                uses.remove(Use.PLOT);
                uses.remove(Use.TOWNHOUSE);
                int homes=Math.max(1,initialPlots());
                for(int i=0;i<homes;i++){
                    flood();
                    int width=Math.max(4,Math.min(7,2+p.size.ordinal())-random.nextInt(2));
                    for(int w=width;w>=3;w--)if(place(Use.PLOT,w,Math.min(14,2*w+random.nextInt(2)),false))break;
                    flood();
                    place(Use.TOWNHOUSE,3,7+random.nextInt(2),false);
                }
                target+=sites.size()-p.arcade.size();
            }else if(p.layout>=15&&p.size==Size.CITY)
                target+=(int)sites.stream().filter(s->s.use()==Use.PLOT).count();
            for(int i=0;i<48&&total()<target;i++){
                Use use=i<uses.size()?uses.get(i):switch(i%5){
                    case 0 -> Use.PLOT;case 1 -> Use.FARMSTEAD;default -> Use.TOWNHOUSE;
                };
                flood();
                if(!place(use)&&i>=uses.size())break;
            }
        }

        private void venue(List<Lot> venues){
            flood();
            if(p.layout>=16&&venues==p.taverns){
                int index=venues.size();
                int d=switch(p.size){
                    case HAMLET -> 8;
                    case VILLAGE -> (p.seed&1)==0?11:8;
                    case MARKET -> index==0?11:8;
                    case BOROUGH -> index==0?14:11;
                    case CITY -> index==0?11:index==1?14:8;
                    default -> 11;
                };
                int w=d==14?6:5;
                if(place(Use.STORE,w,d,false)||d>8&&place(Use.STORE,5,8,false))
                    venues.add(sites.removeLast().lot());
            }else if(place(Use.STORE,5,11,false))venues.add(sites.removeLast().lot());
        }
        // Only the timber arch is reserved. Leave the former wall line open
        // for ordinary lots and cross streets. Woods survive between farm lanes.
        private void greenRoad(Gate g){
            int dx=g.dx(),dz=g.dz(),shift=g.shift();
            for(int v=WALL-3;v<=WALL+3;v++)for(int u=-4;u<=4;u++){
                int i=at(dx*v+dz*(shift+u),dz*v-dx*(shift+u));
                if(Math.abs(u)>1)reserve(i);
                p.clearance.add(new Point(x(i),z(i)));
            }
            int y=g.y(),turn=random.nextBoolean()?1:-1;
            for(int v=WALL+6;v<=r-4;v++){
                if((v%3)==0)shift+=turn;
                if(v==WALL+12)turn=-turn;
                int mid=at(dx*v+dz*shift,dz*v-dx*shift);
                if(land[mid]<p.sea||Math.abs(land[mid]-y)>1)break;
                y=land[mid];
                for(int off=-1;off<=1;off++)pave(mid+(dz-dx*stride)*off,y);
            }
        }
        // A green lane and fenced crofts beyond each viable city gate.
        private void outskirts(Gate gate){
            int dx=gate.dx(),dz=gate.dz(),y=gate.y(),shift=gate.shift();
            if(Math.abs(shift)>24)return;
            for(int side:new int[]{-1,1})for(int step=0;step<2;step++){
                int offset=shift+side*(10+16*step);
                var l=new Lot(dx*61+dz*offset,dz*61-dx*offset,dx,dz,6,12,y,random.nextInt(10000),3,0);
                boolean dry=true;
                for(int a=0;a<=16;a++)for(int b=-7;b<=7;b++){
                    int h=p.height(l.X(b,a-3),l.Z(b,a-3));
                    if(h<p.sea||Math.abs(h-y)>1||taken[at(l.X(b,a-3),l.Z(b,a-3))])dry=false;
                }
                for(int u=0;u<=10+step*16;u++)for(int d=57;d<=59;d++){
                    int h=p.height(dx*d+dz*(shift+u*side),dz*d-dx*(shift+u*side));
                    if(h<p.sea||Math.abs(h-y)>1)dry=false;
                }
                if(!dry)break;
                for(int u=0;u<=10+step*16;u++)for(int d=57;d<=59;d++)
                    pave(at(dx*d+dz*(shift+u*side),dz*d-dx*(shift+u*side)),y);
                for(int v=-2;v<=13;v++)for(int u=-7;u<=7;u++){
                    int i=at(l.X(u,v),l.Z(u,v));
                    reserve(i);p.clearance.add(l.point(u,v));
                    if(v<0&&Math.abs(u)<=1)pave(i,y);
                }
                sites.add(new Site(Use.PLOT,l,0));
            }
        }
        private int at(int x,int z){return (z+r)*stride+x+r;}
        private int x(int i){return i%stride-r;}
        private int z(int i){return i/stride-r;}
        private int y(int i){return road[i]!=0?road[i]:Math.max(p.sea,land[i]);}
        private void reserve(int i){
            taken[i]=true;
            if(p.layout>=16){
                // Every plot already owns an apron around its building.
                // A narrow lane may run right beside the apron.
                blocked[i]=true;
                return;
            }
            for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++){
                if(Math.abs(x(i)+a)<=r&&Math.abs(z(i)+b)<=r)blocked[i+a+b*stride]=true;
            }
        }
        private void flood(){
            Arrays.fill(prev,-1);count=0;
            int edge=p.size==Size.CITY&&p.layout<16?WALL-4:r-2;
            for(int i=0;i<road.length;i++){
                if(road[i]==0||blocked[i]||Math.max(Math.abs(x(i)),Math.abs(z(i)))>edge)continue;
                prev[i]=i;dist[i]=0;queue[count++]=i;
            }
            int first=random.nextInt(4);
            for(int head=0;head<count;head++){
                int i=queue[head];
                for(int k=0;k<4;k++){
                    int n=i+dirs[(first+k)&3];
                    if(prev[n]!=-1||blocked[n]||Math.max(Math.abs(x(n)),Math.abs(z(n)))>edge
                        ||land[n]<p.sea-4||Math.abs(y(n)-y(i))>1)continue;
                    prev[n]=i;dist[n]=dist[i]+1;queue[count++]=n;
                }
            }
        }
        private void pave(int i,int level){
            if(road[i]!=0)return;
            road[i]=level;
            p.paving.put(new Point(x(i),z(i)),level);
        }
        private void connect(int i){
            // Lay the centreline before filling its shoulders to preserve the grade.
            for(int n=i;n!=prev[n];n=prev[n])pave(n,y(n));
            for(int n=i;n!=prev[n];n=prev[n])
                for(int dir:dirs)if((p.layout<16&&!expansion)||!taken[n+dir])pave(n+dir,y(n));
        }
        private boolean levelGate(int dx,int dz,int shift,int roadY){
            int low=roadY,high=roadY;
            for(int u=shift-6;u<=shift+6;u++)for(int a=WALL-4;a<=WALL+5;a++){
                int h=p.height(dx*a+dz*u,dz*a-dx*u);
                low=Math.min(low,h);high=Math.max(high,h);
                if(h<p.sea||high-low>2)return false;
            }
            return true;
        }
        private void gate(int dx,int dz){
            flood();
            int pick=-1,offset=0,cost=Integer.MAX_VALUE;
            for(int s=-WALL+12;s<=WALL-12;s++){
                int i=at(dx*(WALL-4)+dz*s,dz*(WALL-4)-dx*s);
                if(prev[i]<0)continue;
                if(p.layout>=14&&!levelGate(dx,dz,s,y(i)))continue;
                int rise=Math.abs(p.height(dx*WALL+dz*s,dz*WALL-dx*s)-y(i));
                int score=dist[i]+Math.abs(s)/2+rise*4;
                if(score<cost&&rise<=4){pick=i;offset=s;cost=score;}
            }
            if(pick<0)return;
            connect(pick);
            gates.add(new Gate(dx,dz,offset,y(pick)));
            for(int a=WALL-4;a<=WALL+5;a++)for(int u=offset-2;u<=offset+2;u++)
                pave(at(dx*a+dz*u,dz*a-dx*u),y(pick));
        }
        // The second survey starts only after reserving gates, landscaping,
        // house extensions and all older deeds. It can never displace them.
        private Lot farm;
        private static int distance(Lot a,Lot b){return Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z());}
        private void grow(){
            if(p.size!=Size.HAMLET){
                for(var s:sites)if(s.use()==Use.FARMSTEAD&&(farm==null||
                    Math.max(Math.abs(s.lot().x()),Math.abs(s.lot().z()))>Math.max(Math.abs(farm.x()),Math.abs(farm.z()))))farm=s.lot();
                // Retain a working edge farm and hen house as a pair.
                for(var hen:sites)if(hen.use()==Use.COOP)for(var s:sites)
                    if(s.use()==Use.FARMSTEAD&&distance(hen.lot(),s.lot())<=26&&
                       Math.max(Math.abs(s.lot().x()),Math.abs(s.lot().z()))>=r/2)farm=s.lot();
                if(farm==null||Math.max(Math.abs(farm.x()),Math.abs(farm.z()))<r/2){
                    flood();
                    if(place(Use.FARMSTEAD,4,9,true))farm=sites.getLast().lot();
                }
                if(farm!=null){
                    int coop=-1;
                    for(int i=0;i<sites.size();i++)if(sites.get(i).use()==Use.COOP)coop=i;
                    if(coop<0||distance(farm,sites.get(coop).lot())>26){
                        flood();
                        if(place(Use.COOP,3,7,true)&&coop>=0){
                            Site newer=sites.removeLast();
                            gardens.add(sites.set(coop,newer).lot());
                        }
                    }
                    // Profession order is part of the saved world format.
                    // Keep the indexes of the barn, farmhouse and butcher.
                    for(int role:new int[]{12,10,6}){
                        if(p.lots.size()<=role||distance(farm,p.lots.get(role))<22)continue;
                        flood();
                        if(place(Use.STORE,3,7,true)){
                            var lot=sites.removeLast().lot();
                            gardens.add(p.lots.set(role,lot));
                        }
                    }
                }
            }
            int target=initialPlots()+2;
            int preferred=Math.min(7,2+p.size.ordinal());
            for(long n=sites.stream().filter(s->s.use()==Use.PLOT).count();n<target;n++){
                flood();
                boolean found=false;
                for(int w=preferred;w>=3&&!found;w--)found=place(Use.PLOT,w,2*w,false);
                if(!found)break;
            }
            for(int i=0;i<4;i++){
                flood();
                if(!place(Use.STORE,2,4,false))break;
                projects.add(sites.removeLast().lot());
            }
        }
        private boolean place(Use use){
            int w=use.width(),d=w>3?9:7;
            if(p.layout>=16)switch(use){
                case TAILOR,STORE,CARPENTER,BREWERY,APOTHECARY,JEWELER,BOOKSHOP,BOUNTY -> {
                    int extra=random.nextInt(4);
                    if(extra>0&&place(use,w+(extra>1?1:0),d+extra,false))return true;
                }
                default -> {}
            }
            return place(use,w,d,false);
        }
        private boolean place(Use use,int w,int depth,boolean rural){
            int limit=p.size==Size.CITY&&p.layout<16?WALL-6:r-1;
            boolean home=p.layout>=16&&(use==Use.PLOT||use==Use.TOWNHOUSE||use==Use.MANOR);
            int outer=(r*3)/4+(use==Use.PLOT?2:-3);
            if(home&&p.size==Size.CITY)outer+=4;
            int best=Integer.MAX_VALUE,entry=-1,dir=0;
            int first=random.nextInt(4);
            for(int h=0;h<count;h++){
                int i=queue[h],level=y(i);
                if(dist[i]*3>=best)break;
                for(int k=0;k<4;k++){
                    int facing=(first+k)&3,forward=dirs[facing],right=dirs[(facing+3)&3];
                    int last=i+forward*(depth+4);
                    if(Math.abs(x(i))+Math.abs(AXES[facing][0])*(depth+4)>limit||
                        Math.abs(z(i))+Math.abs(AXES[facing][1])*(depth+4)>limit)continue;
                    int side=facing%2==0?z(i):x(i);
                    if(Math.abs(side)+w+1>limit||taken[last]||road[last]!=0||Math.abs(land[last]-level)>4)continue;
                    int score=dist[i]*3;
                    if(home){
                        // Prefer doors near the outskirts with space for variable
                        // setbacks. The flood provides a grade-safe route to town.
                        int edge=Math.max(Math.abs(x(i)),Math.abs(z(i)));
                        score+=Math.max(0,outer-edge)*6
                            +Math.floorMod(17*x(i)+7*z(i)+9*facing+p.seed,12);
                        if(use==Use.TOWNHOUSE&&!sites.isEmpty()&&sites.getLast().use()==Use.PLOT){
                            var neighbour=sites.getLast().lot();
                            score+=Math.min(80,Math.abs(x(i)-neighbour.x())+Math.abs(z(i)-neighbour.z()));
                        }
                    }else if(p.layout>=16&&!rural){
                        score+=Math.max(0,Math.max(Math.abs(x(i)),Math.abs(z(i)))-r/3)*2;
                    }
                    if(rural){
                        int edge=Math.max(Math.abs(x(i)),Math.abs(z(i)));
                        score+=Math.max(0,limit-14-edge)*6;
                        if(farm!=null&&use!=Use.FARMSTEAD){
                            int delta=Math.abs(x(i)-farm.x())+Math.abs(z(i)-farm.z());
                            if(delta>46)continue;
                            score+=delta*9;
                        }
                    }
                    if(use.wet()&&land[last]>=p.sea)score+=85;
                    if(score>=best)continue;
                    boolean ok=true;
                    for(int v=1;v<=depth+4&&ok;v++)for(int u=-w-1;u<=w+1;u++){
                        int n=i+forward*v+right*u;
                        int delta=land[n]-level;
                        if(taken[n]||road[n]!=0||delta>(p.layout>=14?1:2)||delta< -4||land[n]<p.sea-(use.wet()?3:1)){
                            ok=false;break;
                        }
                    }
                    if(!ok)continue;
                    // Do not accept a route that doubles back through its own lot.
                    for(int n=i;n!=prev[n];n=prev[n]){
                        int a=x(n)-x(i),b=z(n)-z(i);
                        int v=a*AXES[facing][0]+b*AXES[facing][1];
                        if(v>0&&v<=depth+5&&Math.abs(a*AXES[facing][1]-b*AXES[facing][0])<=w+2){ok=false;break;}
                    }
                    if(ok){best=score;entry=i;dir=facing;}
                }
            }
            if(entry<0)return false;
            int door=entry+3*dirs[dir];
            var lot=new Lot(x(door),z(door),AXES[dir][0],AXES[dir][1],w,depth,y(entry),random.nextInt(10000),3,0);
            connect(entry);
            for(int v=-2;v<=depth+1;v++)for(int u=-w-1;u<=w+1;u++){
                int i=at(lot.X(u,v),lot.Z(u,v));
                reserve(i);p.clearance.add(lot.point(u,v));
                if(v<0&&Math.abs(u)<=1)pave(i,lot.y());
            }
            // Do not consume planner randomness. Repeated homes cycle through
            // all four designs even when lots are built by separate chunks.
            int variant=Math.floorMod(p.seed+use.ordinal()+p.seed/31,4);
            for(var previous:sites)if(previous.use==use)variant=(previous.variant+1)%4;
            sites.add(new Site(use,lot,variant));
            return true;
        }
    }
}
