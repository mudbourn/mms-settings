package info.mudbourn.mmssettings.mixin;

import info.mudbourn.mmssettings.opac.OpacScreens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.pac.client.gui.MainMenu;

@Mixin(MainMenu.class)
public abstract class MainMenuMixin extends Screen {
    protected MainMenuMixin(Component title) {
        super(title);
    }

    @Inject(
        method = "init",
        at = @At("TAIL"),
        require = 0
    )
    private void mmsSettings$addViewButton(CallbackInfo ci) {
        addRenderableWidget(
            Button.builder(
                Component.translatable("mms_settings.opac.view_button"),
                button -> Minecraft.getInstance().gui.setScreen(OpacScreens.create(
                    this,
                    OpacScreens.CLAIMS
                ))
            )
                .bounds(
                    6,
                    6,
                    80,
                    20
                )
                .build()
        );
    }
}
