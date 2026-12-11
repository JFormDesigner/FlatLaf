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

import java.awt.BorderLayout;
import java.awt.EventQueue;
import java.util.function.Function;
import javax.swing.*;
import org.jdesktop.swingx.*;
import com.jidesoft.swing.*;
import net.miginfocom.swing.MigLayout;

/**
 * @author Karl Tauber
 */
public class FlatHtmlWrappingFixTest
	extends FlatSingleComponentTest
{
	private static final String
		HTML = "<html>",
		_HTML = "</html>",
		TEXT = "الحياة جميلة";
//		TEXT = "hello world";

	private static final String[] TEXTS = {
		TEXT,
		TEXT + "<br>" + TEXT,
		"text" + "<br>" + TEXT,
		"<body width=50>" + TEXT + "</body>", // wrapped on purpose
	};

	public static void main( String[] args ) {
		System.setProperty( "sun.java2d.uiScale", "1.5" );

		EventQueue.invokeLater( () -> {
			launch( FlatHtmlWrappingFixTest::new, args );
		} );
	}

	private void addTest( JPanel panel, String label, Function<String, JComponent> createComp ) {
		panel.add( new JLabel( label ), "newline" );
		for( String html : TEXTS ) {
			panel.add( createComp.apply( HTML + html + _HTML ) );
		}
	}

	@Override
	protected JComponent createSingleComponent() {
		JPanel panel1 = new JPanel( new MigLayout( "insets 0", "", "[top]0") );
		JPanel panel2 = new JPanel( new MigLayout( "insets 0", "", "[top]0") );

		addTest( panel1, "JLabel", html -> new JLabel( html ) );

		addTest( panel1, "JButton", html -> new JButton( html ) );
		addTest( panel1, "JToggleButton", html -> new JToggleButton( html ) );
		addTest( panel1, "JCheckBox", html -> new JCheckBox( html ) );
		addTest( panel1, "JRadioButton", html -> new JRadioButton( html ) );

		addTest( panel1, "JMenu", html -> new JMenu( html ) );
		addTest( panel1, "JMenuItem", html -> new JMenuItem( html ) );
		addTest( panel1, "JCheckBoxMenuItem", html -> new JCheckBoxMenuItem( html ) );
		addTest( panel1, "JRadioButtonMenuItem", html -> new JRadioButtonMenuItem( html ) );

		addTest( panel2, "JToolTip", html -> {
			JToolTip toolTip = new JToolTip();
			toolTip.setTipText( html );
			return toolTip;
		} );

		addTest( panel2, "JComboBox", html -> {
			JComboBox<String> comboBox = new JComboBox<>();
			comboBox.setModel( new DefaultComboBoxModel<>( new String[] { html } ) );
			return comboBox;
		} );

		addTest( panel2, "JList", html -> new JList<>( new String[] { html } ) );
		addTest( panel2, "JTree", html -> new JTree( new String[] { html } ) );
		addTest( panel2, "JTable", html -> new JTable( new Object[][] { { html } }, new Object[] { "Colum 1" } ) );

		addTest( panel2, "JXBusyLabel", html -> {
			JXBusyLabel busyLabel = new JXBusyLabel();
			busyLabel.setText( html );
			return busyLabel;
		} );

		addTest( panel2, "JXHyperlink", html -> {
			JXHyperlink hyperlink = new JXHyperlink();
			hyperlink.setText( html );
			return hyperlink;
		} );

		addTest( panel2, "JideLabel", html -> new JideLabel( html ) );
		addTest( panel2, "JideButton", html -> new JideButton( html ) );
		addTest( panel2, "JideToggleButton", html -> new JideToggleButton( html ) );

		JPanel panel = new JPanel( new BorderLayout() );
		panel.add( panel1, BorderLayout.WEST );
		panel.add( panel2, BorderLayout.EAST );
		return panel;
	}
}
