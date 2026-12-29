package ages.town;

import ages.Decor;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.*;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;

/** The text lives in the chunk. No marker entities or per-tick lookups. */
public final class Signboard extends BlockEntity {
    static final String TAVERN_HOURS="Tavern Hours";
    static BlockEntityType<Signboard> TYPE;
    String first="",second="";
    static void register(){
        TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,Identifier.parse("crafttheages:signboard"),
            new BlockEntityType<>(Signboard::new,Decor.signboards()));
    }
    public Signboard(BlockPos pos,BlockState state){super(TYPE,pos,state);}
    static boolean isSign(BlockState state){
        return state.getBlock() instanceof SignBlock||Decor.id(state).startsWith("guild_");
    }
    void write(String top,String bottom){
        first=top;second=bottom;
        if(level!=null){
            setChanged();
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
        }
    }
    @Override protected void saveAdditional(ValueOutput out){
        super.saveAdditional(out);out.putString("Name",first);out.putString("Detail",second);
    }
    @Override protected void loadAdditional(ValueInput in){
        super.loadAdditional(in);first=in.getStringOr("Name","");second=in.getStringOr("Detail","");
        // Recognize the old generated hours plaque without renaming a shop or a waypost.
        if(first.equals("Publican")&&second.equals(Hours.label(Resident.Trade.TAVERN))
                &&Decor.id(getBlockState()).equals("guild_plaque"))first=TAVERN_HOURS;
    }
    @Override public net.minecraft.nbt.CompoundTag getUpdateTag(HolderLookup.Provider lookup){return saveCustomOnly(lookup);}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}

    static void shop(Mason m,Plan.Lot lot,Resident.Trade trade,int u,int h,int v,Direction face){
        String id="guild_"+trade.name().toLowerCase(java.util.Locale.ROOT);
        if(Decor.state(id,face)==null)return;
        place(m,lot.X(u,v),lot.y()+h,lot.Z(u,v),face,id,Establishments.name(m.plan,lot,trade),Establishments.kind(trade));
    }
    static void road(Mason m,int x,int y,int z,Direction face,String first,String second){
        place(m,x,y,z,face,"guild_waypost",first,second);
    }
    static void plaque(Mason m,int x,int y,int z,Direction face,String first,String second){
        String id=switch(first){
            case "Blue room","Green room","Dining room","Town gaol" -> "guild_brass";
            case "Wanted","Homestead","Market","Lodging" -> "guild_parchment";
            default -> first.startsWith("Stall ")?"guild_parchment":"guild_plaque";
        };
        place(m,x,y,z,face,id,first,second);
    }
    static void place(Mason m,int x,int y,int z,Direction face,String id,String first,String second){
        var pos=new BlockPos(m.cx+x,y,m.cz+z);
        if(!m.clip.isInside(pos))return;
        m.put(x,y,z,Decor.state(id,face));
        // On world-gen threads only populate the new entity. Notifying a partially
        // generated neighbor here can block the chunk that's being assembled.
        if(m.world.getBlockEntity(pos) instanceof Signboard board){
            board.first=first;board.second=second;
            if(m.world instanceof net.minecraft.server.level.ServerLevel)board.write(first,second);
        }
    }
}
