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
import net.minecraft.nbt.NBTTagString;
import net.minecraft.nbt.NBTBase;
import javax.annotation.Nullable;

public class StringProperty extends ComponentProperty<String> {
    private final String defaultValue;

    public StringProperty(String namespace, String name) {
        this(namespace, name, null);
    }

    public StringProperty(String namespace, String name, @Nullable String defaultValue) {
        super(namespace, name);
        this.defaultValue = defaultValue == null ? "" : defaultValue;
    }

    private String limit(String value) {
        if(value.length() > 32)
            return value.substring(0, 32);
        return value;
    }

    @Override
    public String parse(String str) {
        return limit(str);
    }

    @Override
    public String toString(String value) {
        return value;
    }

    @Override
    public String read(@Nullable NBTBase element) {
        if(element == null)
            return defaultValue;
        if(element.getId() != Constants.NBT.TAG_STRING)
            return defaultValue;
        var value = ((net.minecraft.nbt.NBTTagString) element).getString();
        return limit(value);
    }

    @Override
    public NBTBase write(String value) {
        return new NBTTagString(value);
    }

    @Override
    public String defaultValue() {
        return defaultValue;
    }
}
