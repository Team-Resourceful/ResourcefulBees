
package com.teamresourceful.resourcefulbees.common.registries.minecraft;

import com.teamresourceful.resourcefulbees.common.commands.arguments.BeeArgument;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModConstants;
import com.teamresourceful.resourcefulbees.common.registries.RegistryHelper;
import com.teamresourceful.resourcefullib.common.exceptions.UtilityClassException;
import com.teamresourceful.resourcefullib.common.registry.RegistryEntry;
import com.teamresourceful.resourcefullib.common.registry.ResourcefulRegistry;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModArguments {

    private ModArguments() throws UtilityClassException {
        throw new UtilityClassException();
    }

    public static final ResourcefulRegistry<SerializableArgument.Type<?>> ARGUMENTS = RegistryHelper.create(BuiltInRegistries.COMMAND_ARGUMENT_TYPE, ModConstants.MOD_ID);

    public static final RegistryEntry<SerializableArgument.Type<BeeArgument>> BEE_TYPE = ARGUMENTS.register("bee", () -> BeeArgument.TYPE);
}
