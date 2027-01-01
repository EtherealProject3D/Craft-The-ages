import java.util.*;

/**
 * Compiles overlapping wooden joints, overlays and inlays into non-overlapping
 * quads at asset generation time. In a common plane the last material owns
 * the intersection. Nothing depends on depth bias or draw order in the game.
 */
final class CatalogMesh {
    // Face order is down, up, west, east, north, south.
    private static final int[] NORMAL={1,1,0,0,2,2}, U={0,0,2,2,0,0}, V={2,2,1,1,1,1};
    private static final double EPS=1e-6;
    record Turn(String axis,double angle,double pivotY){
        String json(){
            return "\"rotation\":{\"origin\":"+MedievalCatalog.coord(8,pivotY,8)
                +",\"axis\":\""+axis+"\",\"angle\":"+angle+"},";
        }
    }
    private record Rect(double u,double v,double endU,double endV){
        boolean overlaps(Rect r){
            return u<r.endU-EPS&&endU>r.u+EPS&&v<r.endV-EPS&&endV>r.v+EPS;
        }
        boolean contains(Rect r){
            return u<=r.u+EPS&&v<=r.v+EPS&&endU>=r.endU-EPS&&endV>=r.endV-EPS;
        }
        void subtract(Rect r,List<Rect> pieces){
            if(!overlaps(r)){pieces.add(this);return;}
            if(r.u>u+EPS)pieces.add(new Rect(u,v,r.u,endV));
            if(r.endU<endU-EPS)pieces.add(new Rect(r.endU,v,endU,endV));
            double left=Math.max(u,r.u),right=Math.min(endU,r.endU);
            if(r.v>v+EPS)pieces.add(new Rect(left,v,right,r.v));
            if(r.endV<endV-EPS)pieces.add(new Rect(left,r.endV,right,endV));
        }
    }
    private record Box(String texture,String overlay,String sides,Turn rotation,double[] lo,double[] hi,boolean emissive){
        double plane(int face){return (face%2==0?lo:hi)[NORMAL[face]];}
        Rect rect(int face){return new Rect(lo[U[face]],lo[V[face]],hi[U[face]],hi[V[face]]);}
        String element(double[] from,double[] to,String faces){
            return "{"+(rotation==null?"":rotation.json())
                +(emissive?"\"light_emission\":15,\"shade_direction_override\":\"up\",":"")+"\"from\":"+MedievalCatalog.coord(from)
                +",\"to\":"+MedievalCatalog.coord(to)+",\"faces\":{"+faces+"}}";
        }
        String faceJson(int side,Rect cut){
            String name=MedievalCatalog.FACES[side];
            boolean badge=sides!=null&&sides.contains(name);
            Rect all=rect(side);
            double width=all.endU-all.u,height=all.endV-all.v;
            double u=badge?0:Math.max(0,Math.min(all.u,16-width));
            double v=badge?0:Math.max(0,Math.min(side<2?all.v:16-hi[1],16-height));
            double du=(badge?16:Math.min(16,width))/width,dv=(badge?16:Math.min(16,height))/height;
            // A clipped patch keeps the original UV scale and orientation.
            boolean mirrorU=side==3||side==4,mirrorV=side!=1;
            double left=u+du*(mirrorU?all.endU-cut.endU:cut.u-all.u);
            double top=v+dv*(mirrorV?all.endV-cut.endV:cut.v-all.v);
            var uv=MedievalCatalog.coord(left,top,Math.min(16,left+du*(cut.endU-cut.u)),
                Math.min(16,top+dv*(cut.endV-cut.v)));
            boolean solid=hi[0]-lo[0]==16&&hi[1]-lo[1]==16&&hi[2]-lo[2]==16;
            return "\""+name+"\":{\"texture\":"+(badge?overlay:texture)+",\"uv\":"+uv
                +(solid?",\"cullface\":\""+name+"\"":"")+"}";
        }
    }
    // Compare the actual world-space planes, including rotated canvas and beams.
    private record Vec(double x,double y,double z){
        static Vec axis(int axis,double sign){
            return new Vec(axis==0?sign:0,axis==1?sign:0,axis==2?sign:0);
        }
        Vec rotate(Turn rotation,boolean point){
            if(rotation==null)return this;
            double angle=Math.toRadians(rotation.angle),cos=Math.cos(angle),sin=Math.sin(angle);
            double ox=point?8:0,oy=point?rotation.pivotY:0,oz=point?8:0;
            double a=x-ox,b=y-oy,c=z-oz;
            return switch(rotation.axis){
                case "x" -> new Vec(x,oy+b*cos-c*sin,oz+b*sin+c*cos);
                case "z" -> new Vec(ox+a*cos-b*sin,oy+a*sin+b*cos,z);
                default -> throw new IllegalArgumentException(rotation.axis);
            };
        }
        double dot(Vec b){return x*b.x+y*b.y+z*b.z;}
    }
    private record Plane(long x,long y,long z,long depth){
        Plane(Vec n,Vec midpoint){
            this(Math.round(n.x/EPS),Math.round(n.y/EPS),Math.round(n.z/EPS),Math.round(n.dot(midpoint)/EPS));
        }
    }
    private record Patch(Vec center,Vec u,Vec v,double halfWidth,double halfHeight){
        double radius(Vec axis){return Math.abs(u.dot(axis))*halfWidth+Math.abs(v.dot(axis))*halfHeight;}
        boolean separated(Patch b,Vec axis){
            return Math.abs(center.dot(axis)-b.center.dot(axis))>=radius(axis)+b.radius(axis)-EPS;
        }
        boolean overlaps(Patch b){
            return !separated(b,u)&&!separated(b,v)&&!separated(b,b.u)&&!separated(b,b.v);
        }
    }
    private final Map<Plane,List<Patch>> surfaces=new HashMap<>();
    private void check(String name,Box box,int side,Rect r){
        double[] xyz=new double[3];
        xyz[NORMAL[side]]=box.plane(side);
        xyz[U[side]]=(r.u+r.endU)/2;
        xyz[V[side]]=(r.v+r.endV)/2;
        Vec center=new Vec(xyz[0],xyz[1],xyz[2]).rotate(box.rotation,true);
        Vec normal=Vec.axis(NORMAL[side],side%2==0?-1:1).rotate(box.rotation,false);
        Patch patch=new Patch(center,Vec.axis(U[side],1).rotate(box.rotation,false),
            Vec.axis(V[side],1).rotate(box.rotation,false),(r.endU-r.u)/2,(r.endV-r.v)/2);
        var finished=surfaces.computeIfAbsent(new Plane(normal,center),k->new ArrayList<>());
        if(finished.stream().anyMatch(patch::overlaps))
            throw new IllegalStateException(name+" has overlapping "+MedievalCatalog.FACES[side]+" faces at "+center);
        finished.add(patch);
    }
    private final List<Box> boxes=new ArrayList<>();
    void clear(){boxes.clear();}
    void add(String texture,String overlay,String sides,Turn rotation,double[] from,double[] to){
        boxes.add(new Box(texture,overlay,sides,rotation,from,to,false));
    }
    // Full atlas frames on the front and back preserve animated flame silhouettes.
    void glow(String texture,double x,double y,double z,double X,double Y,double Z){
        boxes.add(new Box(texture,texture,"north south",null,new double[]{x,y,z},new double[]{X,Y,Z},true));
    }

    private List<Rect> visible(int index,int side){
        Box box=boxes.get(index);
        Rect face=box.rect(side);
        double depth=box.plane(side);
        List<Rect> pieces=List.of(face);
        for(int j=0;j<boxes.size()&&!pieces.isEmpty();j++){
            Box other=boxes.get(j);
            if(j==index||!Objects.equals(box.rotation,other.rotation))continue;
            Rect cover=other.rect(side);
            if(!face.overlaps(cover))continue;
            double outward=(other.plane(side)-depth)*(side%2==0?-1:1);
            if(Math.abs(outward)<EPS&&j>index){
                var clipped=new ArrayList<Rect>();
                for(var piece:pieces)piece.subtract(cover,clipped);
                pieces=clipped;
            }else if(outward>=EPS&&cover.contains(face)&&
                    (other.plane(side^1)-depth)*(side%2==0?-1:1)<=EPS){
                // Discard hidden faces at fully enclosed joints.
                return List.of();
            }
        }
        return pieces;
    }

    List<String> elements(String name){
        var output=new ArrayList<String>();
        surfaces.clear();
        for(int i=0;i<boxes.size();i++){
            Box box=boxes.get(i);
            StringJoiner faces=new StringJoiner(",");
            for(int side=0;side<6;side++){
                for(var rect:visible(i,side)){
                    check(name,box,side,rect);
                    var json=box.faceJson(side,rect);
                    if(rect.equals(box.rect(side)))faces.add(json);
                    else{
                        var lo=box.lo.clone();var hi=box.hi.clone();
                        lo[U[side]]=rect.u;lo[V[side]]=rect.v;
                        hi[U[side]]=rect.endU;hi[V[side]]=rect.endV;
                        output.add(box.element(lo,hi,json));
                    }
                }
            }
            if(faces.length()!=0)output.add(box.element(box.lo,box.hi,faces.toString()));
        }
        return output;
    }
}
