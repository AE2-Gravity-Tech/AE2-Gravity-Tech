package com.lumina.ae2_gvt.client;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.client.screen.OrderMachineScreen;
import com.lumina.ae2_gvt.client.screen.GravityFactoryScreen;
import com.lumina.ae2_gvt.client.screen.LargeGravityFactoryScreen;

import appeng.init.client.InitScreens;
import com.lumina.ae2_gvt.menus.Menus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = AE2GravityTech.MODID, value = Dist.CLIENT)
public final class GravityFactoryClient {
    private GravityFactoryClient() {
    }

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        InitScreens.register(event, Menus.GRAVITY_FACTORY.get(), GravityFactoryScreen::new, "/screens/gravity_processing_factory.json");
        InitScreens.register(event, Menus.LARGE_GRAVITY_FACTORY.get(), LargeGravityFactoryScreen::new, "/screens/large_gravity_factory.json");
        InitScreens.register(event, Menus.GRAVITON_COLLIDER.get(), OrderMachineScreen::new, "/screens/graviton_collider.json");
        InitScreens.register(event, Menus.SPACE_ELEVATOR.get(), OrderMachineScreen::new, "/screens/space_elevator.json");
    }
}
