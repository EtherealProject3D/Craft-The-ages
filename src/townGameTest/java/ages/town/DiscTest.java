package ages.town;

import ages.Ages;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class DiscTest {
    @GameTest public void jukeboxDiscs(GameTestHelper h){
        checkDisc(h,"tavern",4132.005470,1);
        checkDisc(h,"games_hall",2674.988118,2);
        checkDisc(h,"alehouse",7213.711407,3);
        h.succeed();
    }

    private static void checkDisc(GameTestHelper h,String mix,double seconds,int signal){
        var w=h.getLevel();
        var local=new BlockPos(2*signal,2,3);
        var pos=h.absolutePos(local);
        h.setBlock(local,Blocks.JUKEBOX);
        var box=(JukeboxBlockEntity)w.getBlockEntity(pos);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(pos.north()));
        var item=Ages.item("music_disc_"+mix);
        var stack=new ItemStack(item);
        var song=JukeboxSong.fromStack(stack).orElseThrow().value();
        h.assertTrue(stack.get(DataComponents.MAX_STACK_SIZE)==1
            && song.soundEvent().value().location().toString().equals("crafttheages:music_disc."+mix)
            && Math.abs(song.lengthInSeconds()-seconds)<.001 && song.comparatorOutput()==signal,
            mix+" song metadata");

        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        h.useBlock(local,player);
        h.assertTrue(player.getMainHandItem().isEmpty() && box.getTheItem().is(item)
            && w.getBlockState(pos).getValue(JukeboxBlock.HAS_RECORD) && box.getSongPlayer().isPlaying()
            && song.equals(box.getSongPlayer().getSong()) && box.getComparatorOutput()==signal,
            mix+" insertion and playback");
        h.useBlock(local,player);
        h.assertTrue(box.getTheItem().isEmpty() && !w.getBlockState(pos).getValue(JukeboxBlock.HAS_RECORD)
            && !box.getSongPlayer().isPlaying() && box.getComparatorOutput()==0,mix+" ejection must stop playback");
        int count=w.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(1)).stream()
            .map(ItemEntity::getItem).filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(count==1,mix+" must eject exactly one disc");
    }
}
