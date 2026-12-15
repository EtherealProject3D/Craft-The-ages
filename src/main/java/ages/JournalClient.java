package ages;

import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

public final class JournalClient implements ClientModInitializer {
    public static final List<java.util.function.BiConsumer<net.minecraft.world.entity.player.Player,List<Component>>> supplements=new ArrayList<>();
    @Override public void onInitializeClient(){
        var key=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.crafttheages.journal",InputConstants.KEY_J,KeyMapping.Category.MISC));
        var tests=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.crafttheages.playtest",InputConstants.KEY_F7,KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            while(tests.consumeClick()){
                if(client.player!=null&&client.gui.screen()==null)client.gui.setScreen(new PlaytestScreen());
            }
            while(key.consumeClick()&&client.player!=null){
                int flags=client.player.getAttachedOrElse(Journal.pages,0);
                List<Component> pages=new ArrayList<>();
                pages.add(Component.translatable("journal.crafttheages.intro"));
                for(int i=0;i<Journal.ENTRIES.length;i++)
                    if((flags&(1<<i))!=0) pages.add(Component.translatable("journal.crafttheages."+Journal.ENTRIES[i]));
                for(var supplement:supplements)supplement.accept(client.player,pages);
                client.gui.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(pages)));
            }
        });
    }
}
