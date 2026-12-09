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
package org.patryk3211.powergrid.electricity.base;

import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.math.AxisAlignedBB;
import javax.annotation.Nullable;
import org.patryk3211.powergrid.utility.Lang;

public interface IDecoratedTerminal {
    ITextComponent POSITIVE = Lang.builder()
            .translate("generic.positive_terminal")
            .style(TextFormatting.RED)
            .component();
    ITextComponent NEGATIVE = Lang.builder()
            .translate("generic.negative_terminal")
            .style(TextFormatting.BLUE)
            .component();
    ITextComponent COMMON = Lang.builder()
            .translate("generic.common")
            .style(TextFormatting.BLUE)
            .component();
    ITextComponent CONNECTOR = Lang.builder()
            .translate("generic.terminal")
            .style(TextFormatting.GRAY)
            .component();
    ITextComponent CONTROL = Lang.builder()
            .translate("generic.control_terminal")
            .style(TextFormatting.DARK_GREEN)
            .component();
    ITextComponent TAP = Lang.builder()
            .translate("generic.tap")
            .style(TextFormatting.GRAY)
            .component();
    ITextComponent SOCKET = Lang.builder()
            .translate("generic.socket")
            .style(TextFormatting.YELLOW)
            .component();
    ITextComponent CORD = Lang.builder()
            .translate("generic.cord")
            .style(TextFormatting.GRAY)
            .component();
    ITextComponent INPUT = Lang.builder()
            .translate("generic.input")
            .style(TextFormatting.GRAY)
            .component();
    ITextComponent OUTPUT = Lang.builder()
            .translate("generic.output")
            .style(TextFormatting.GRAY)
            .component();
    ITextComponent RESET = Lang.builder()
            .translate("generic.reset")
            .style(TextFormatting.GRAY)
            .component();
    ITextComponent CASE_COMMON = Lang.builder()
            .translate("generic.case_common")
            .style(TextFormatting.BLUE)
            .component();

    int RED = 0xFF3B3B;
    int BLUE = 0x3B80FF;
    int GRAY = 0xAAAAAA;
    int GREEN = 0x00AA00;

    @Nullable
    ITextComponent getName();
    AxisAlignedBB getOutline();

    default int getColor() {
        return GRAY;
    }
}
