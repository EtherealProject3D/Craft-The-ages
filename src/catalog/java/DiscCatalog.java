import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import javax.imageio.ImageIO;

/** Small vinyl records with gilded tankard, die and barley labels. No sound files are bundled. */
public final class DiscCatalog {
    public static void generate(){
        disc("tavern","Tavern",4132.005470,1,0x9c3948,0x642336,
            ".#######..",
            "########..",
            ".#....####",
            ".#.#.#.#.#",
            ".#.#.#.#.#",
            ".#.#.#.###",
            ".#.....#..",
            ".#######..");
        disc("games_hall","Games Hall",2674.988118,2,0x46539a,0x29285f,
            ".########.",
            "#........#",
            "#.##..##.#",
            "#.##..##.#",
            "#...##...#",
            "#...##...#",
            "#.##..##.#",
            "#.##..##.#",
            "#........#",
            ".########.");
        disc("alehouse","Alehouse",7213.711407,3,0x397760,0x19453c,
            "....##....",
            "..#.##.#..",
            ".###..###.",
            "..######..",
            ".#..##..#.",
            ".###..###.",
            "..######..",
            "....##....",
            "....##....",
            "....##....");
    }

    private static void disc(String mix,String title,double seconds,int signal,int light,int dark,String... glyph){
        String id="music_disc_"+mix;
        String model=MedievalCatalog.NS+"item/"+id;
        String songKey="jukebox_song.crafttheages."+mix;
        MedievalCatalog.locale.put("item.crafttheages."+id,title+" Music Disc");
        MedievalCatalog.locale.put(songKey,"Craft The Ages - "+title);
        MedievalCatalog.write("data/crafttheages/jukebox_song/"+mix+".json",
            "{\"sound_event\":\"crafttheages:music_disc."+mix+"\",\"description\":{\"translate\":\""+songKey+
            "\"},\"length_in_seconds\":"+seconds+",\"comparator_output\":"+signal+"}");
        MedievalCatalog.write(MedievalCatalog.ROOT+"items/"+id+".json",
            "{\"model\":{\"type\":\"minecraft:model\",\"model\":\""+model+"\"}}");
        MedievalCatalog.write(MedievalCatalog.ROOT+"models/item/"+id+".json",
            "{\"parent\":\"minecraft:item/template_music_disc\",\"textures\":{\"layer0\":\""+model+"\"}}");

        var icon=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<32;y++)for(int x=0;x<32;x++){
            double dx=x-15.5,dy=y-15.5,r=Math.hypot(dx,dy);
            if(r>15)continue;
            boolean lit=dx+dy<0;
            int color;
            if(r>14.1||r<9&&r>8)color=0x100f1c;
            else if(r>=9){
                // Narrow ridges catch a diagonal reflection across the grooves.
                boolean groove=(int)r%2==0;
                if(Math.abs(dx-dy)<4)color=groove?0x545971:0x777b92;
                else if(Math.abs(dx-dy)<7)color=groove?0x35384b:0x46495e;
                else color=groove?0x1c1c2a:0x2c2b3e;
            }else if(r>7)color=lit?0xffda85:0xb77a40;
            else color=lit?light:dark;
            icon.setRGB(x,y,0xff000000|color);
        }
        for(int y=0;y<glyph.length;y++){
            String row=glyph[y];
            for(int x=0;x<row.length();x++)if(row.charAt(x)=='#')
                icon.setRGB((32-row.length())/2+x,(32-glyph.length)/2+y,y<4?0xffffedb0:0xfff6bf63);
        }
        try{
            var file=MedievalCatalog.output.resolve(MedievalCatalog.ROOT+"textures/item/"+id+".png");
            Files.createDirectories(file.getParent());
            ImageIO.write(icon,"png",file.toFile());
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private DiscCatalog(){}
}
