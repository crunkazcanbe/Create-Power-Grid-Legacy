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
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTBase;
import javax.annotation.Nullable;

public class BooleanProperty extends ComponentProperty<Boolean> {
    Boolean defaultValue = false;

    public BooleanProperty(String namespace, String name) {
        super(namespace, name);
    }

    public BooleanProperty(String namespace, String name, Boolean defaultValue) {
        super(namespace, name);
        this.defaultValue = defaultValue;
    }

    @Override
    public Boolean parse(String value) {
        return Boolean.valueOf(value);
    }

    @Override
    public String toString(Boolean value) {
        return Boolean.toString(value);
    }

    @Override
    public Boolean read(@Nullable NBTBase element) {
        if(element == null)
            return false;
        if(element.getId() != Constants.NBT.TAG_BYTE)
            return false;
        return ((NBTTagByte) element).getByte() != 0;
    }

    @Override
    public NBTBase write(Boolean value) {
        return new NBTTagByte((byte) (value ? 1 : 0));
    }

    @Override
    public Boolean defaultValue() {
        return defaultValue;
    }
}
