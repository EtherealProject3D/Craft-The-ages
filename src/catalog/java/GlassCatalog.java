import java.util.List;

/** Open crystal goblets, their contents, and the convex return for the oak bar. */
final class GlassCatalog {
    private GlassCatalog(){}

    private static void box(String material,double x,double y,double z,double X,double Y,double Z){
        MedievalCatalog.b(material,x,y,z,X,Y,Z);
    }

    // The two front panels face north and west. Their setbacks and foot rails continue
    // straight into the counters adjoining the east and south edges.
    static void outsideCorner(){
        String frame=MedievalCatalog.W, panel=MedievalCatalog.D, trim=MedievalCatalog.C;
        box(panel,3,0,3,16,2,16);
        box(frame,4,2,4,16,14,16);
        box(frame,2.5,2,2.5,4.5,14,4.5);
        box(frame,14,2,2.5,16,14,4);
        box(frame,2.5,2,14,4,14,16);
        box(panel,4.5,3,3,14,13,4);
        box(panel,3,3,4.5,4,13,14);
        for(int y:new int[]{3,12}){
            box(trim,4.5,y,2.8,14,y+.65,3);
            box(trim,2.8,y,4.5,3,y+.65,14);
        }
        box(MedievalCatalog.FLOOR,2,14,2,16,15,16);
        box(MedievalCatalog.O,1,15,1,16,16,16);
        box(trim,0,2,0,16,3,1);
        box(trim,0,2,1,1,3,16);
        for(int offset:new int[]{4,13}){
            box(MedievalCatalog.K,offset,1.5,1,offset+1,2.5,4);
            box(MedievalCatalog.K,1,1.5,offset,4,2.5,offset+1);
        }
    }

    // Leave the sides between the cut facets open. Empty glasses stay see-through
    // on the same solid render layer as the wooden shelves behind them.
    static void glass(double x,double y,double z,double k,String liquid){
        String crystal="packed_ice", glint="quartz_block_top";
        box(crystal,x-1.6*k,y,z-1.6*k,x+1.6*k,y+.4*k,z+1.6*k);
        box(glint,x-.48*k,y+.4*k,z-.48*k,x+.48*k,y+1.4*k,z+.48*k);
        box(crystal,x-1.44*k,y+1.4*k,z-1.44*k,x+1.44*k,y+1.85*k,z+1.44*k);
        box(glint,x-1.85*k,y+1.85*k,z-1.85*k,x+1.85*k,y+2.1*k,z+1.85*k);
        for(int dx:new int[]{-1,1})for(int dz:new int[]{-1,1}){
            double a=x+dx*1.61*k,b=z+dz*1.61*k;
            box(crystal,a-.24*k,y+2.1*k,b-.24*k,a+.24*k,y+5.25*k,b+.24*k);
        }
        MedievalCatalog.cupWall(crystal,x,y+5.25*k,z,y+5.5*k,2*k,1.45*k);
        MedievalCatalog.cupWall(glint,x,y+5.5*k,z,y+5.74*k,2*k,1.58*k);
        // A specular streak at one side of the bowl catches the light from the aisle.
        box(glint,x-1.42*k,y+4.55*k,z+1.65*k,x-.92*k,y+5.25*k,z+1.85*k);
        if(liquid==null)return;
        String body=switch(liquid){
            case "water"->"light_blue_wool";
            case "milk"->"white_wool";
            case "apple_juice"->"orange_wool";
            case "grape_juice"->"purple_wool";
            case "berry_juice"->"red_wool";
            case "lemonade"->"yellow_wool";
            default->throw new IllegalArgumentException(liquid);
        };
        box(body,x-1.57*k,y+2.1*k,z-1.57*k,x+1.57*k,y+4.86*k,z+1.57*k);
        box(glint,x-.95*k,y+4.86*k,z-.85*k,x-.62*k,y+4.94*k,z+.38*k);
        if(liquid.equals("lemonade")){
            box("yellow_wool",x+.48*k,y+5.4*k,z-2.25*k,x+1.65*k,y+6.5*k,z-1.94*k);
            box("lime_wool",x,y+5.68*k,z-2*k,x+.56*k,y+6.2*k,z-1.6*k);
        }
    }

    static void items(){
        for(String id:List.of("empty_glass","water","milk","apple_juice","grape_juice","berry_juice","lemonade")){
            MedievalCatalog.textures.clear();
            MedievalCatalog.mesh.clear();
            MedievalCatalog.extent=new double[]{48,48,48,-16,-16,-16};
            glass(8,4,8,1.4,id.equals("empty_glass")?null:id);
            MedievalCatalog.textures.put("particle","minecraft:block/packed_ice");
            MedievalCatalog.servingModel(id);
        }
        MedievalCatalog.write(MedievalCatalog.ROOT+"items/empty_glass.json",
            "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"crafttheages:item/empty_glass\"}}");
        MedievalCatalog.locale.put("item.crafttheages.empty_glass","Empty Glass");
    }
}
