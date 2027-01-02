/*
 * Copyright 2027 FormDev Software
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.formdev.flatlaf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

public class TestLinuxFontPolicy
{
	@Test
	void kdeDefaultFont() {
		String[] families = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
		String expected = Arrays.asList( families ).contains( "Noto Sans" ) ? "Noto Sans" : Font.SANS_SERIF;

		for( String setting : new String[] { null, "", "   " } ) {
			Font font = LinuxFontPolicy.createKDEFont( setting, null, null );
			assertEquals( expected, font.getFamily() );
			assertEquals( Font.PLAIN, font.getStyle() );
			assertEquals( 13, font.getSize() );
		}
	}

	@Test
	void kdeConfiguredFont() {
		Font font = LinuxFontPolicy.createKDEFont( "Dialog,12,-1,5,75,1,0,0,0,0", null, "1.5" );
		assertEquals( Font.DIALOG, font.getFamily() );
		assertEquals( Font.BOLD | Font.ITALIC, font.getStyle() );
		assertEquals( 24, font.getSize() );
	}
}
