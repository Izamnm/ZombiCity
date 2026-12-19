package com.zombicity;

import com.zombicity.menu.ShopMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ZombiCity.MODID);

    public static final RegistryObject<MenuType<ShopMenu>> SHOP = MENUS.register("shop",
            () -> IForgeMenuType.create(ShopMenu::fromNetwork));

    private ModMenus() {}
}
