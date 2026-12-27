package com.teamresourceful.resourcefulbees.common.setup.data.honeydata.fluid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.teamresourceful.resourcefulbees.api.data.honey.fluid.HoneyFluidAttributesData;
import com.teamresourceful.resourcefullib.common.item.LazyHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Rarity;

public record CustomHoneyFluidAttributesData(
        int lightLevel,
        float fallDistanceModifier,
        boolean canDrownIn,
        boolean canExtinguish,
        boolean canConvertToSource,
        boolean supportsBoating,
        boolean canHydrate, Rarity rarity,
        LazyHolder<SoundEvent> bucketFill,
        LazyHolder<SoundEvent> bucketEmpty,
        LazyHolder<SoundEvent> extinguishSound
) implements HoneyFluidAttributesData {

    private static final Codec<LazyHolder<SoundEvent>> SOUND_CODEC = Identifier.CODEC.xmap(LazyHolder.map(BuiltInRegistries.SOUND_EVENT), LazyHolder::getId);
    public static final CustomHoneyFluidAttributesData DEFAULT = new CustomHoneyFluidAttributesData(1, 0.15F, true, true, true, false, false, Rarity.COMMON, LazyHolder.of(BuiltInRegistries.SOUND_EVENT, SoundEvents.BUCKET_FILL), LazyHolder.of(BuiltInRegistries.SOUND_EVENT, SoundEvents.BUCKET_EMPTY), LazyHolder.of(BuiltInRegistries.SOUND_EVENT, SoundEvents.GENERIC_EXTINGUISH_FIRE));
    public static final Codec<HoneyFluidAttributesData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, 15).fieldOf("lightLevel").orElse(1).forGetter(HoneyFluidAttributesData::lightLevel),
            Codec.FLOAT.optionalFieldOf("fallDistanceModifier", 0.5f).forGetter(HoneyFluidAttributesData::fallDistanceModifier),
            Codec.BOOL.optionalFieldOf("canDrownIn", true).forGetter(HoneyFluidAttributesData::canDrownIn),
            Codec.BOOL.optionalFieldOf("canExtinguish", false).forGetter(HoneyFluidAttributesData::canExtinguish),
            Codec.BOOL.optionalFieldOf("canConvertToSource", false).forGetter(HoneyFluidAttributesData::canConvertToSource),
            Codec.BOOL.optionalFieldOf("supportsBoating", false).forGetter(HoneyFluidAttributesData::supportsBoating),
            Codec.BOOL.optionalFieldOf("canHydrate", false).forGetter(HoneyFluidAttributesData::canHydrate),
            Rarity.CODEC.optionalFieldOf("rarity", Rarity.COMMON).forGetter(HoneyFluidAttributesData::rarity),
            SOUND_CODEC.optionalFieldOf("fillSound", LazyHolder.of(BuiltInRegistries.SOUND_EVENT, SoundEvents.BUCKET_FILL)).forGetter(HoneyFluidAttributesData::bucketFill),
            SOUND_CODEC.optionalFieldOf("emptySound", LazyHolder.of(BuiltInRegistries.SOUND_EVENT, SoundEvents.BUCKET_EMPTY)).forGetter(HoneyFluidAttributesData::bucketEmpty),
            SOUND_CODEC.optionalFieldOf("extinguishSound", LazyHolder.of(BuiltInRegistries.SOUND_EVENT, SoundEvents.GENERIC_EXTINGUISH_FIRE)).forGetter(HoneyFluidAttributesData::extinguishSound)
    ).apply(instance, CustomHoneyFluidAttributesData::new));
}
