package ages.forest;

import java.util.*;

/** Immutable local positions. The same seed reconstructs a growing tree after a reload. */
public final class TreeForm {
    public enum Species {
        OAK(7,3), BIRCH(9,2), SPRUCE(12,3), POPLAR(11,2), DARK_OAK(8,4),
        ACACIA(6,3), JUNGLE(14,3), CHERRY(6,3), PINE(13,3), REDWOOD(18,3), WILLOW(7,3);
        final int height,radius;
        Species(int h,int r){height=h;radius=r;}
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public String timber(){return switch(this){case PINE,REDWOOD -> "spruce"; case WILLOW -> "oak"; default -> id();};}
        public boolean conifer(){return this==SPRUCE||this==PINE||this==REDWOOD;}
    }
    public record Cell(int x,int y,int z){}
    public enum Kind { STEM, LIMB, TIP, LEAF }
    public record Part(Kind kind,int scale,int direction){}
    public static final int MATURE=3;
    private static final int[] DX={0,1,0,-1},DZ={-1,0,1,0};
    private static final Part LEAF=new Part(Kind.LEAF,0,0);
    public final Map<Cell,Part> parts=new LinkedHashMap<>();
    public final int height;
    private final Random rng;
    private final Species species;
    private final int stage;

    public TreeForm(Species tree,long seed,int age){
        species=tree;
        stage=age;
        rng=new Random(seed);
        int grown=tree.height+rng.nextInt(3);
        height=switch(age){case 1->3;case 2->(grown+3)/2;case 3->grown;default->throw new IllegalArgumentException();};
        int width=age==1?1:age==2?2:switch(tree){
            case BIRCH,POPLAR,ACACIA,CHERRY -> 3;
            case DARK_OAK,REDWOOD -> 4;
            default -> 3+rng.nextInt(2);
        };
        for(int y=0;y<height;y++){
            int girth=Math.max(1,width-(y*width/height)/2-(y==height-1?1:0));
            parts.put(new Cell(0,y,0),new Part(Kind.STEM,girth,0));
        }
        if(age==1){
            ring(0,2,0,1.25);
        }else if(tree.conifer()){
            int bottom=switch(tree){case SPRUCE->2;case PINE->height/2;default->height/3;};
            for(int y=bottom;y<height;y++){
                double fraction=(double)(height-y)/(height-bottom);
                double r=1+fraction*(age==2?1.1:2.25);
                if((y-bottom)%2==0&&y<height-2){
                    int facing=rng.nextInt(4);
                    for(int i=0;i<4;i++)arm(y,(facing+i)%4,r>2.3,1.0);
                }else r*=.86;
                ring(0,y,0,r);
            }
        }else{
            boolean column=tree==Species.POPLAR;
            boolean narrow=column||tree==Species.BIRCH;
            int base=switch(tree){
                case POPLAR -> 2;
                case JUNGLE -> height-5;
                case ACACIA -> height-3;
                case CHERRY,WILLOW -> 2;
                default -> height/3;
            };
            int first=rng.nextInt(4);
            int arms=age==2?3:narrow?5:7;
            for(int i=0;i<arms;i++){
                int y=Math.min(height-2,Math.max(1,base+i*(height-base-1)/arms));
                int dir=(first+i)%4;
                boolean extend=age==3&&!narrow&&(i<4||rng.nextBoolean());
                arm(y,dir,extend,age==2?1.1:column?1.05:tree==Species.ACACIA?1.85:1.55);
            }
            int crown=tree==Species.ACACIA?height-1:narrow?base+1:Math.max(2,height-3);
            for(int y=crown;y<height;y++){
                double r=tree.radius*(age==2?.57:1.0);
                if(column)r=1.48;
                if(y==height-1&&tree!=Species.ACACIA)r*=.76;
                ring(0,y,0,r);
            }
        }
        ring(0,height,0,age==1||tree.conifer()||tree==Species.POPLAR?.75:tree==Species.ACACIA?2.35:1.45);
        if(tree==Species.WILLOW&&age==3){
            for(var p:new ArrayList<>(parts.keySet())){
                if(p.x*p.x+p.z*p.z<8||rng.nextInt(3)!=0)continue;
                int length=1+rng.nextInt(4);
                for(int i=1;i<=length&&p.y-i>0;i++)leaf(p.x,p.y-i,p.z);
            }
        }
        // Give every leaf a connected route to wood, including drooping willow fronds.
        distances();
    }

    private void arm(int y,int d,boolean extend,double leaves){
        int x=DX[d],z=DZ[d];
        parts.put(new Cell(x,y,z),new Part(Kind.LIMB,stage==3?2:1,d));
        if(extend){
            x*=2;z*=2;y++;
            parts.put(new Cell(x,y,z),new Part(Kind.TIP,1,d));
        }
        if(leaves>0){
            if(species.conifer()||stage==2)ring(x,y,z,leaves);
            ring(x,y+1,z,leaves*.82);
        }
    }
    private void leaf(int x,int y,int z){parts.putIfAbsent(new Cell(x,y,z),LEAF);}
    private void ring(int x,int y,int z,double r){
        int n=(int)Math.ceil(r);
        for(int i=-n;i<=n;i++)for(int j=-n;j<=n;j++){
            double d=i*i+j*j;
            if(d<=r*r&&(d<1.1||d<(r-.55)*(r-.55)||rng.nextDouble()<.77))leaf(x+i,y,z+j);
        }
    }
    private void distances(){
        var queue=new ArrayDeque<Cell>();
        parts.forEach((pos,part)->{if(part.kind!=Kind.LEAF)queue.add(pos);});
        while(!queue.isEmpty()){
            var p=queue.removeFirst();
            var part=parts.get(p);
            int next=part.kind==Kind.LEAF?part.scale+1:1;
            if(next>6)continue;
            for(int i=0;i<6;i++){
                var n=i<4?new Cell(p.x+DX[i],p.y,p.z+DZ[i]):new Cell(p.x,p.y+(i==4?1:-1),p.z);
                if(parts.get(n)==LEAF){
                    parts.put(n,new Part(Kind.LEAF,next,0));
                    queue.addLast(n);
                }
            }
        }
        parts.values().removeIf(part->part==LEAF);
    }
}
