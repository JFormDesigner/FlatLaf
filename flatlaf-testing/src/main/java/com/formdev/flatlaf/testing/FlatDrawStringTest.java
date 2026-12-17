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

package com.formdev.flatlaf.testing;

import static java.awt.RenderingHints.*;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.util.Arrays;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.fonts.inter.FlatInterFont;
import com.formdev.flatlaf.fonts.jetbrains_mono.FlatJetBrainsMonoFont;
import com.formdev.flatlaf.fonts.roboto.FlatRobotoFont;
import com.formdev.flatlaf.fonts.roboto_mono.FlatRobotoMonoFont;
import com.formdev.flatlaf.util.FontUtils;
import com.formdev.flatlaf.util.JavaCompatibility;
import net.miginfocom.swing.*;

/**
 * @author Karl Tauber
 */
public class FlatDrawStringTest
	extends JPanel
{
	public static void main( String[] args ) {
		SwingUtilities.invokeLater( () -> {
			FlatInterFont.installLazy();
			FlatJetBrainsMonoFont.installLazy();
			FlatRobotoFont.installLazy();
			FlatRobotoMonoFont.installLazy();

			FlatTestFrame frame = FlatTestFrame.create( args, "FlatDrawStringTest" );
			frame.showFrame( FlatDrawStringTest::new );
		} );
	}

	FlatDrawStringTest() {
		initComponents();

		String[] availableFontFamilyNames = FontUtils.getAvailableFontFamilyNames().clone();
		Arrays.sort( availableFontFamilyNames );

		Font currentFont = UIManager.getFont( "Label.font" );
		String currentFamily = currentFont.getFamily();

		// initialize font families combobox
		String[] families = {
			// regular
			"Arial", "Cantarell", "DejaVu Sans",
			"Dialog", "Helvetica Neue", "Liberation Sans", "Noto Sans", "Open Sans",
			"SansSerif", "Segoe UI", "Tahoma", "Ubuntu", "Verdana", ".SF NS Text",
			FlatInterFont.FAMILY,
			FlatRobotoFont.FAMILY,

			// light, semibold
			"Segoe UI Light", "Segoe UI Semibold",
			"HelveticaNeue-Thin", "HelveticaNeue-Medium",
			"Lato Light", "Ubuntu Light", "Cantarell Light",
			"Lato Semibold", "Ubuntu Medium", "Montserrat SemiBold",
			FlatInterFont.FAMILY_LIGHT, FlatInterFont.FAMILY_SEMIBOLD,
			FlatRobotoFont.FAMILY_LIGHT, FlatRobotoFont.FAMILY_SEMIBOLD,

			// monospaced
			"Monospaced", "Consolas", "Courier New", "Menlo", "Liberation Mono", "Ubuntu Mono",
			FlatJetBrainsMonoFont.FAMILY, FlatRobotoMonoFont.FAMILY,
		};
		Arrays.sort( families, String.CASE_INSENSITIVE_ORDER );
		DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
		for( String family : families ) {
			if( Arrays.binarySearch( availableFontFamilyNames, family ) >= 0 )
				model.addElement( family );
		}
		fontField.setModel( model );
		fontField.setSelectedItem( currentFamily );
		updateFontMetricsLabel();

		textField.getDocument().addDocumentListener( new DocumentListener() {
			@Override public void insertUpdate( DocumentEvent e ) { textChanged(); }
			@Override public void removeUpdate( DocumentEvent e ) { textChanged(); }
			@Override public void changedUpdate( DocumentEvent e ) {}
		} );

		String text = textField.getText();
		float[] scaleFactors = { 1f, 1.25f, 1.5f, 1.75f };

		for( float scaleFactor : scaleFactors ) {
			add( new JLabel( String.valueOf( scaleFactor ) ), "newLine" );

			add( text, scaleFactor, 270, "split 4" );
			add( text, scaleFactor, 0, null );
			add( text, scaleFactor, 90, null );
			add( text, scaleFactor, 180, null );
		}
	}

	private void add( String text, float scaleFactor, int angle, Object constraints ) {
		add( new Painter( text, scaleFactor, angle ), constraints );
	}

	private void fontChanged() {
		String family = (String) fontField.getSelectedItem();

		Font font = UIManager.getFont( "defaultFont" );
		if( font.getFamily().equals( family ) )
			return;

		Font newFont = FontUtils.getCompositeFont( family, font.getStyle(), font.getSize() );
		UIManager.put( "defaultFont", newFont );
		updateFontMetricsLabel();

		FlatLaf.updateUILater();
	}

	private void updateFontMetricsLabel() {
		Font font = UIManager.getFont( "defaultFont" );
		FontMetrics fm = getFontMetrics( font );
		fontMetricsLabel.setText( String.format( "%s %d    height %d   ascent %d   descent %d   max ascent %d   max descent %d   leading %d",
			font.getFamily(), font.getSize(),
			fm.getHeight(), fm.getAscent(), fm.getDescent(),
			fm.getMaxAscent(), fm.getMaxDescent(), fm.getLeading()
		) );
	}

	private void lcdContrastChanged() {
		int lcdContrast  = lcdContrastSlider.getValue();

		for( Component c : getComponents() ) {
			if( c instanceof Painter )
				((Painter)c).setLcdContrast( lcdContrast );
		}

		repaint();
	}

	private void textChanged() {
		String text = textField.getText();

		for( Component c : getComponents() ) {
			if( c instanceof Painter )
				((Painter)c).setText( text );
		}

		revalidate();
		repaint();
	}

	private void initComponents() {
		// JFormDesigner - Component initialization - DO NOT MODIFY  //GEN-BEGIN:initComponents
		JPanel panel1 = new JPanel();
		JLabel fontLabel = new JLabel();
		fontField = new JComboBox<>();
		fontMetricsLabel = new JLabel();
		JLabel label1 = new JLabel();
		lcdContrastSlider = new JSlider();
		JLabel textLabel = new JLabel();
		textField = new JTextField();

		//======== this ========
		setBorder(null);
		setLayout(new MigLayout(
			"insets dialog,hidemode 3",
			// columns
			"[left]",
			// rows
			"[top]" +
			"[top]"));

		//======== panel1 ========
		{
			panel1.setLayout(new MigLayout(
				"hidemode 3",
				// columns
				"[fill]" +
				"[fill]" +
				"[fill]",
				// rows
				"[]" +
				"[]" +
				"[]"));

			//---- fontLabel ----
			fontLabel.setText("Font:");
			panel1.add(fontLabel, "cell 0 0");

			//---- fontField ----
			fontField.setMaximumRowCount(25);
			fontField.addActionListener(e -> fontChanged());
			panel1.add(fontField, "cell 1 0");

			//---- fontMetricsLabel ----
			fontMetricsLabel.setText("text");
			panel1.add(fontMetricsLabel, "cell 2 0");

			//---- label1 ----
			label1.setText("LCD Contrast:");
			panel1.add(label1, "cell 0 1");

			//---- lcdContrastSlider ----
			lcdContrastSlider.setMinimum(99);
			lcdContrastSlider.setMaximum(250);
			lcdContrastSlider.addChangeListener(e -> lcdContrastChanged());
			panel1.add(lcdContrastSlider, "cell 1 1 2 1");

			//---- textLabel ----
			textLabel.setText("Text:");
			panel1.add(textLabel, "cell 0 2");

			//---- textField ----
			textField.setText("Hello World");
			panel1.add(textField, "cell 1 2 2 1");
		}
		add(panel1, "north");
		// JFormDesigner - End of component initialization  //GEN-END:initComponents
	}

	// JFormDesigner - Variables declaration - DO NOT MODIFY  //GEN-BEGIN:variables
	private JComboBox<String> fontField;
	private JLabel fontMetricsLabel;
	private JSlider lcdContrastSlider;
	private JTextField textField;
	// JFormDesigner - End of variables declaration  //GEN-END:variables

	//---- class Painter ------------------------------------------------------

	private static class Painter
		extends JComponent
	{
		private String text;
		private int lcdContrast;
		private final float scaleFactor;
		private final int angle;

		Painter( String text, float scaleFactor, int angle ) {
			this.text = text;
			this.scaleFactor = scaleFactor;
			this.angle = angle;

			// make sure that text antialiasing info is set
			setUI( null );
		}

		void setText( String text ) {
			this.text = text;
		}

		void setLcdContrast( int lcdContrast ) {
			this.lcdContrast = lcdContrast;
		}

		@Override
		public Dimension getPreferredSize() {
			FontMetrics fm = getFontMetrics( getFont() );
			int width = fm.stringWidth( text );
			int height = fm.getHeight() + (fm.getAscent() * 7);

			// compute component size using JRE scaling
			Rectangle r = scaleTo1x( scaleFactor, 0, 0, width, height );

			return (angle == 0 || angle == 180)
				? new Dimension( r.width, r.height )
				: ((angle == 90 || angle == 270)
					? new Dimension( r.height, r.width )
					: new Dimension( r.width, r.width ));
		}

		@Override
		protected void paintComponent( Graphics _g ) {
			Graphics2D g = (Graphics2D) _g;
			int width = getWidth();
			int height = getHeight();

/*
			// paint rectangle at 1x
			HiDPIUtils.paintAtScale1x( g, 0, 0, width, height,
				(g2d, x2, y2, width2, height2, scaleFactor2) -> {
					g2d.setColor( Color.red );
					g2d.drawRect( 0, 0, width2 - 1, height2 - 1 );
				} );
*/

			FontMetrics fm = getFontMetrics( getFont() );
			int x = 0;
			int y = fm.getAscent();

			if( angle == 90 )
				g.translate( width, 0 );
			else if( angle == 180 )
				g.translate( width, height );
			else if( angle == 270 )
				g.translate( 0, height );
			g.rotate( Math.toRadians( angle ) );
			g.scale( scaleFactor, scaleFactor );

			g.setColor( getForeground() );

			// 1) raw
//			g.drawString( text, x, y );
//			y += fm.getAscent();

			// 2) as JLabel
			Graphics g2 = g.create();
			JavaCompatibility.drawStringUnderlineCharAt( this, g2, text, -1, x, y );
			g2.dispose();
			y += fm.getAscent();

			// 3) outline
			Graphics2D g3 = (Graphics2D) g.create();
			g3.setRenderingHint( KEY_ANTIALIASING, VALUE_ANTIALIAS_ON );
			drawStringOutline( g3, text, x, y );
			g3.dispose();
			y += fm.getAscent();

			// 4-9) antialiased
			Object[] hints = {
				VALUE_TEXT_ANTIALIAS_ON,
				VALUE_TEXT_ANTIALIAS_GASP,
				VALUE_TEXT_ANTIALIAS_LCD_HBGR,
				VALUE_TEXT_ANTIALIAS_LCD_HRGB,
				VALUE_TEXT_ANTIALIAS_LCD_VBGR,
				VALUE_TEXT_ANTIALIAS_LCD_VRGB,
			};
			for( Object hint : hints ) {
				Graphics2D g4 = (Graphics2D) g.create();
				g4.setRenderingHint( KEY_TEXT_ANTIALIASING, hint );
				if( lcdContrast >= 100 )
					g4.setRenderingHint( KEY_TEXT_LCD_CONTRAST, lcdContrast );
				g4.drawString( text, x, y );
				g4.dispose();
				y += fm.getAscent();
			}
		}

		private void drawStringOutline( Graphics2D g, String text, int x, int y ) {
			// TextLayout does not support empty text
			if( text.isEmpty() )
				return;

			Font font = g.getFont();
			FontRenderContext frc = g.getFontRenderContext();
			TextLayout layout = new TextLayout( text, font, frc );

			Shape outline = layout.getOutline( AffineTransform.getTranslateInstance( x, y ) );
			g.fill( outline );
		}

		/**
		 * Scales a rectangle in the same way as the JRE does in
		 * sun.java2d.pipe.PixelToParallelogramConverter.fillRectangle(),
		 * which is used by Graphics.fillRect().
		 *
		 * This is a copy of HiDPIUtils.scale()
		 */
		private static Rectangle scaleTo1x( double scaleFactor, int x, int y, int width, int height ) {
			double px = (x * scaleFactor);
			double py = (y * scaleFactor);

			double newX = normalize( px );
			double newY = normalize( py );
			double newWidth  = normalize( px + (width * scaleFactor) ) - newX;
			double newHeight = normalize( py + (height * scaleFactor) ) - newY;

			return new Rectangle( (int) Math.floor( newX ), (int) Math.floor( newY ), (int) newWidth, (int) newHeight );
		}

		private static double normalize( double value ) {
			return Math.floor( value + 0.25 ) + 0.25;
		}
	}
}
