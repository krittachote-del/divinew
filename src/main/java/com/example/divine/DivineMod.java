package com.example.divine;

import com.example.divine.entity.DivineEntity;
import com.example.divine.network.DivineNetwork;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(DivineMod.MODID)
public class DivineMod {
    public static final String MODID = "divine";

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    public static final RegistryObject<EntityType<DivineEntity>> DIVINE =
            ENTITY_TYPES.register("divine", () -> EntityType.Builder
                    .of(DivineEntity::new, MobCategory.MONSTER)
                    .sized(2.5F, 6.0F)
                    .fireImmune()
                    .build(MODID + ":divine"));

    public static final RegistryObject<Item> DIVINE_SPAWN_EGG =
            ITEMS.register("divine_spawn_egg", () -> new ForgeSpawnEggItem(
                    DIVINE, 0xFFFFFF, 0xFFD700, new Item.Properties()));

    public DivineMod() {
        DivineNetwork.register();
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITY_TYPES.register(bus);
        ITEMS.register(bus);
        bus.addListener(this::onEntityAttributes);
    }

    private void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(DIVINE.get(), DivineEntity.createAttributes().build());
    }
}
