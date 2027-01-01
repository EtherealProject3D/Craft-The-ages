package ages.town;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

/** Freestanding workshop inns. All projections stay outside the room grid. */
final class InnShell extends Frontage {
    private final int floor,ceiling;

    InnShell(Mason m,Plan.Lot l){
        super(m,l,Resident.Trade.INNKEEPER);
        floor=InnLayout.floor(l);
        ceiling=floor+(w==11?8:4);
    }

    void build(){
        for(int u=-w;u<=w;u++)for(int v=0;v<=d;v++){
            m.set(u,0,v,SPRUCE_PLANKS);
            for(int h=floor;h<=ceiling;h+=4){
                if(v==0||v==d)beam(u,h,v,right);
                else if(Math.abs(u)==w)beam(u,h,v,front);
                else m.set(u,h,v,SPRUCE_PLANKS);
            }
        }
        // Posts coincide with the bedroom partitions. A wider blind bay
        // in the west wall gives the hearth and its flue a solid backing.
        int[] sides=switch(w){
            case 7 -> new int[]{0,4,9,14,18};
            case 9 -> new int[]{0,4,9,13,18,22};
            default -> new int[]{0,5,11,16,22,26};
        };
        int[] street=switch(w){
            case 7 -> new int[]{-7,-3,3,7};
            case 9 -> new int[]{-9,-6,-3,3,6,9};
            default -> new int[]{-11,-7,-3,3,7,11};
        };
        wall(front,street);
        wall(back,w==11?new int[]{-11,-7,-4,0,4,7,11}:new int[]{-w,-4,0,4,w});
        wall(left,sides);
        wall(right,sides);
        porch();
        roofline();
        chimney();
    }

    private void wall(Direction face,int[] posts){
        boolean end=face==front||face==back;
        int du=face==left?-1:face==right?1:0;
        int dv=face==front?-1:face==back?1:0;
        int bay=0;
        for(int i=posts[0];i<=posts[posts.length-1];i++){
            if(i==posts[bay+1]&&bay+2<posts.length)bay++;
            int start=posts[bay],width=posts[bay+1]-start;
            int u=end?i:du*w,v=end?(face==front?0:d):i;
            boolean post=i==start||i==start+width;
            boolean hearth=face==left&&Math.abs(v-InnLayout.hearth(lot))<=1;
            boolean entry=face==front&&Math.abs(u)<3;
            int light=start+width/2;
            boolean window=i==light||width>=5&&i==light+1;
            for(int base=0;base<ceiling;base+=base==0?floor:4){
                int top=base==0?floor-1:3;
                if(hearth){
                    for(int h=1;h<=top;h++)m.set(u,base+h,v,STONE_BRICKS);
                    continue;
                }
                if(post){
                    m.set(u,base+1,v,base==0?STONE_BRICKS:wood);
                    for(int h=2;h<=top;h++)m.set(u,base+h,v,wood);
                    if(base==0)decor(u+du,top,v+dv,"corbel",face);
                    continue;
                }
                boolean glazed=entry?base==floor+4&&Math.abs(u)<=1:window;
                decor(u,base+1,v,base==0?"fieldstone":glazed?"crossed_panel":"lime_plaster",face);
                for(int h=2;h<=top;h++){
                    if(glazed&&(base!=0||h<top))glass(u,base+h,v,face);
                    else decor(u,base+h,v,h==top?"braced_panel":"lime_plaster",face);
                }
                if(glazed&&(face==front||base==floor&&i==light))
                    decor(u+du,base+1,v+dv,"flower_box",face);
            }
            // Project the sill plate over the lower lights on carved brackets.
            beam(u+du,floor,v+dv,end?right:front);
            if(post&&face!=front&&!hearth&&i!=0&&i!=d)
                decor(u+du,2,v+dv,"wall_lantern",face);
        }
    }

    private void porch(){
        for(int u=-w;u<=w;u++)for(int v=-3;v<0;v++){
            int a=Math.abs(u);
            if(v==-3&&a>2)continue;
            m.set(u,0,v,u==0?SMOOTH_STONE:a<=2?STONE_BRICKS:(u+v)%3==0?ANDESITE:COBBLESTONE);
        }
        door(0,1,0,back,SPRUCE_DOOR);
        beam(0,3,0,right);
        for(int side:new int[]{-1,1}){
            for(int h=1;h<=3;h++)m.set(side,h,0,wood);
            decor(2*side,1,-2,"stone_plinth",front);
            m.set(2*side,2,-2,wood);
            m.set(2*side,3,-2,wood);
            decor(2*side,2,-3,"wall_lantern",front);
            decor(side,3,-2,"knee_brace",side<0?right:left);
            decor(3*side,floor+2,-1,"inn_banner",front);
            decor(side*w,2,-1,"wall_lantern",front);
            decor(side*(w-1),1,-2,"tree_planter",front);
        }
        sign(-1,2,-1,front,"Lodging",Hours.label(job));
        sign(1,2,-1,front,"Dining room",Hours.kitchenLabel());
        Signboard.shop(m,lot,job,-w,3,-2,front);
        for(int u=-2;u<=2;u++){
            beam(u,4,-2,right);
            if(Math.abs(u)<2)m.set(u,5,-2,u==0?WOOL.blue():WOOL.yellow());
        }
        m.set(0,6,-2,wood);
        decor(0,5,-3,"inn_banner",front);
        for(int v=-3;v<=-1;v++)for(int u=-3;u<=3;u++){
            int h=7-Math.abs(u);
            if(u==0)beam(u,h,v,front);
            else tile(u,h,v,u<0?right:left,v==-3);
        }
    }

    private void tile(int u,int h,int v,Direction up,boolean trim){
        m.set(u,h,v,trim?DARK_OAK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,up):
            Mason.palette("mcwroofs:deepslate_steep_roof",DEEPSLATE_TILE_STAIRS,up));
    }

    // A transverse ridge carries the street gables and smaller rear dormers.
    private void roofline(){
        for(int v=-1;v<=d+1;v++){
            int rise=Math.min(v,d-v),h=ceiling+rise+1;
            for(int u=-w-1;u<=w+1;u++){
                boolean verge=Math.abs(u)>w;
                if(Math.abs(u)==w)gable(u,v,rise);
                if(v==d/2){
                    beam(u,h,v,right);
                    if(verge)m.set(u,h+1,v,DARK_OAK_SLAB);
                }else{
                    Direction up=v<d/2?back:front;
                    tile(u,h,v,up,verge);
                    if(verge&&rise>0)m.set(u,h-1,v,DARK_OAK_STAIRS.defaultBlockState()
                        .setValue(HORIZONTAL_FACING,up.getOpposite()).setValue(HALF,Half.TOP));
                }
            }
        }
        dormer(0,w==11?5:4,front);
        for(int side:new int[]{-1,1}){
            if(w>7)dormer(side*(w-2),2,front);
            dormer(side*(w-4),2,back);
        }
        if(w==11)dormer(0,3,back);
    }

    private void gable(int u,int v,int rise){
        Direction face=u<0?left:right;
        int offset=Math.abs(v-d/2);
        for(int n=1;n<=rise;n++){
            int h=ceiling+n;
            if(n%4==0)beam(u,h,v,front);
            else if(n==rise||offset%4==0)m.set(u,h,v,wood);
            else if(offset%4==2&&n%4>=2)glass(u,h,v,face);
            else decor(u,h,v,n%4==1?"crossed_panel":"lime_plaster",face);
        }
    }

    private void dormer(int center,int radius,Direction face){
        Direction up=face.getOpposite();
        for(int j=-radius;j<=radius;j++){
            int u=center+j,rise=radius-Math.abs(j),top=ceiling+rise+1;
            Direction pitch=j<0?right:left;
            for(int inset=-1;inset<=rise;inset++){
                int v=face==front?inset:d-inset;
                // Remove just the old pitch under this cross-gable. Where
                // slopes meet, form the inside corner in either chunk order.
                if(inset==-1)beam(u,ceiling,v,right);
                else if(inset<rise)m.set(u,ceiling+inset+1,v,AIR);
                if(inset==0)for(int n=1;n<=rise;n++){
                    int h=ceiling+n;
                    if(radius==2&&j==0)glass(u,h,v,face);
                    else if(n==rise||Math.abs(j)==2)m.set(u,h,v,wood);
                    else if(Math.abs(j)<=1&&n<=2)glass(u,h,v,face);
                    else decor(u,h,v,n==1||j==0?"crossed_panel":"lime_plaster",face);
                }
                if(j==0){
                    beam(u,top,v,front);
                    if(inset==-1&&radius>=4){
                        m.set(u,top+1,v,DARK_OAK_SLAB);
                        decor(u,top-1,v,"wall_lantern",face);
                    }
                }else if(inset==rise){
                    var valley=Mason.palette("mcwroofs:deepslate_steep_roof",DEEPSLATE_TILE_STAIRS,up);
                    if(valley.hasProperty(STAIRS_SHAPE))valley=valley.setValue(STAIRS_SHAPE,
                        pitch==up.getClockWise()?StairsShape.INNER_RIGHT:StairsShape.INNER_LEFT);
                    m.set(u,top,v,valley);
                }else tile(u,top,v,pitch,inset==-1);
            }
        }
    }

    private void chimney(){
        int x=-w-1,cap=ceiling+InnLayout.hearth(lot)+3;
        for(int i=-1;i<=1;i++){
            int v=InnLayout.hearth(lot)+i;
            for(int h=1;h<=cap;h++){
                boolean band=h==cap||h==ceiling||h==floor;
                m.set(x,h,v,band?POLISHED_ANDESITE:h<floor?STONE_BRICKS:BRICKS);
                if(h<=floor)m.set(x-1,h,v,band?POLISHED_ANDESITE:STONE_BRICKS);
            }
            m.set(x-1,floor+1,v,BRICK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,right));
            if(i!=0)m.set(x,cap+1,v,BRICK_WALL);
        }
    }
}
