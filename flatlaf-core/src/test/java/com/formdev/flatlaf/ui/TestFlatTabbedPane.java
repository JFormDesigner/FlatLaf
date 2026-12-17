/*
 * Copyright 2026 FormDev Software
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

package com.formdev.flatlaf.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.text.GlyphView;
import javax.swing.text.View;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * @author Karl Tauber
 */
public class TestFlatTabbedPane
{
	@BeforeAll
	static void setup() {
		TestUtils.setup( false );
	}

	@AfterAll
	static void cleanup() {
		TestUtils.cleanup();
	}

	/**
	 * Painting a disabled tab with HTML title must not permanently repaint the tabbed pane.
	 */
	@Test
	void disabledHtmlTab() {
		TestTabbedPaneUI ui = new TestTabbedPaneUI();
		TestTabbedPane tabbedPane = new TestTabbedPane();
		tabbedPane.setUI( ui );
		tabbedPane.addTab( "first", new JPanel() );
		tabbedPane.addTab( "<html>some <b>bold</b> text</html>", new JPanel() );
		tabbedPane.setSize( 400, 200 );
		tabbedPane.doLayout();

		// enabled
		assertNoRepaintWhenPainted( tabbedPane );
		Color enabledColor = ui.getHtmlForeground( 1 );
		assertNotEquals( ui.disabledForeground, enabledColor );

		// disabled
		tabbedPane.setEnabledAt( 1, false );
		paint( tabbedPane ); // changes color in HTML view, which may repaint once
		assertNoRepaintWhenPainted( tabbedPane );
		assertEquals( ui.disabledForeground, ui.getHtmlForeground( 1 ) );

		// change disabled color
		ui.disabledForeground = Color.red;
		paint( tabbedPane );
		assertEquals( Color.red, ui.getHtmlForeground( 1 ) );
		assertNoRepaintWhenPainted( tabbedPane );

		// enabled again
		tabbedPane.setEnabledAt( 1, true );
		paint( tabbedPane );
		assertEquals( enabledColor, ui.getHtmlForeground( 1 ) );
		assertNoRepaintWhenPainted( tabbedPane );
	}

	private static void assertNoRepaintWhenPainted( TestTabbedPane tabbedPane ) {
		tabbedPane.repaintCount = 0;
		paint( tabbedPane );
		assertEquals( 0, tabbedPane.repaintCount );
	}

	private static void paint( JTabbedPane tabbedPane ) {
		BufferedImage image = new BufferedImage( tabbedPane.getWidth(), tabbedPane.getHeight(), BufferedImage.TYPE_INT_ARGB );
		Graphics2D g = image.createGraphics();
		try {
			tabbedPane.paint( g );
		} finally {
			g.dispose();
		}
	}

	//---- class TestTabbedPane -----------------------------------------------

	private static class TestTabbedPane
		extends JTabbedPane
	{
		int repaintCount;

		@Override
		public void repaint( long tm, int x, int y, int width, int height ) {
			repaintCount++;
			super.repaint( tm, x, y, width, height );
		}
	}

	//---- class TestTabbedPaneUI ---------------------------------------------

	private static class TestTabbedPaneUI
		extends FlatTabbedPaneUI
	{
		Color getHtmlForeground( int tabIndex ) {
			GlyphView view = findGlyphView( getTextViewForTab( tabIndex ) );
			assertNotNull( view );
			return view.getForeground();
		}

		private static GlyphView findGlyphView( View view ) {
			if( view instanceof GlyphView )
				return (GlyphView) view;

			int viewCount = view.getViewCount();
			for( int i = 0; i < viewCount; i++ ) {
				GlyphView result = findGlyphView( view.getView( i ) );
				if( result != null )
					return result;
			}
			return null;
		}
	}
}
