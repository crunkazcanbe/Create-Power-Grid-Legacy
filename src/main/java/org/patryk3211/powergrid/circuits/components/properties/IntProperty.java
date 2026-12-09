/*
 * Copyright 2025 patryk3211
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modified 2026 for Minecraft 1.12.2 (Create: Power Grid Legacy).
 */
package org.patryk3211.powergrid.circuits.components.properties;

import net.minecraftforge.common.util.Constants;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTBase;
import javax.annotation.Nullable;

public class IntProperty extends ComponentProperty<Integer> {
    private final int defaultValue;
    private final int min;
    private final int max;

    public IntProperty(String namespace, String name, int defaultValue, int min, int max) {
        super(namespace, name);
        this.defaultValue = defaultValue;
        this.min = min;
        this.max = max;
    }

    private int limit(int value) {
        if(value < min)
            return min;
        if(value > max)
            return max;
        return value;
    }

    @Override
    public Integer parse(String str) throws NumberFormatException {
        var value = Integer.parseInt(str);
        return limit(value);
    }

    @Override
    public String toString(Integer value) {
        return Integer.toString(value);
    }

    @Override
    public Integer read(@Nullable NBTBase element) {
        if(element == null)
            return defaultValue;
        if(element.getId() != Constants.NBT.TAG_INT)
            return defaultValue;
        var value = ((NBTTagInt) element).getInt();
        return limit(value);
    }

    @Override
    public NBTBase write(Integer value) {
        return new NBTTagInt(value);
    }

    @Override
    public Integer defaultValue() {
        return defaultValue;
    }
}
