/*
 * Copyright 2023 FormDev Software GmbH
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

import java.awt.Rectangle;
import java.awt.Window;
import javax.swing.JOptionPane;
import com.formdev.flatlaf.util.SystemInfo;

/**
 * Native methods for macOS.
 * <p>
 * <b>Note</b>: This is private API. Do not use!
 *
 * <h2>Methods that use windows as parameter</h2>
 *
 * For all methods that accept a {@link java.awt.Window} as parameter,
 * the underlying macOS window must be already created,
 * otherwise the method fails. You can use following to ensure this:
 * <pre>{@code
 * if( !window.isDisplayable() )
 *     window.addNotify();
 * }</pre>
 * or invoke the method after packing the window. E.g.
 * <pre>{@code
 * window.pack();
 * }</pre>
 *
 * @author Karl Tauber
 * @since 3.3
 */
public class FlatNativeMacLibrary
{
	private static int API_VERSION_MACOS = 2007;

	/**
	 * Checks whether native library is loaded/available.
	 * <p>
	 * <b>Note</b>: It is required to invoke this method before invoking any other
	 *              method of this class. Otherwise, the native library may not be loaded.
	 */
	public static boolean isLoaded() {
		return SystemInfo.isMacOS && FlatNativeLibrary.isLoaded( API_VERSION_MACOS );
	}

	/** @since 3.7.2 */ public native static boolean setWindowAppearance( Window window, String appearance );
	public native static boolean setWindowRoundedBorder( Window window, float radius, float borderWidth, int borderColor );

	/**
	 * Disables the animation that macOS may play when the given window appears.
	 * The native window must be already created.
	 *
	 * @since 3.8
	 */
	public native static boolean disableWindowAnimation( Window window );

	/** @since 3.4 */
	public static final int
		BUTTONS_SPACING_DEFAULT = 0,
		BUTTONS_SPACING_MEDIUM = 1,
		BUTTONS_SPACING_LARGE = 2;

	/** @since 3.4 */ public native static boolean setWindowButtonsSpacing( Window window, int buttonsSpacing );
	/** @since 3.4 */ public native static Rectangle getWindowButtonsBounds( Window window );
	/** @since 3.4 */ public native static boolean isWindowFullScreen( Window window );
	/** @since 3.4 */ public native static boolean toggleWindowFullScreen( Window window );

	/**
	 * Re-assigns the application main menu, which forces macOS to redraw the screen menu bar.
	 * <p>
	 * Workaround for a macOS 27 issue where the screen menu bar shows only the Apple menu
	 * and the application menu, if the Java menu bar was installed a bit "late" after
	 * application launch. (issue #1153)
	 *
	 * @since 3.8
	 */
	public native static boolean refreshScreenMenuBar();

	/**
	 * Registers the given TrueType/OpenType font file in CoreText (process scope).
	 * <p>
	 * If invoked before the JDK enumerates available fonts, the JDK loads the font
	 * as native CoreText font, which supports font fallback (e.g. for CJK characters).
	 * (issue #1174)
	 * <p>
	 * CoreText reads the font file lazily, so the file must not be deleted
	 * while the application is running.
	 *
	 * @return for each font in the file four strings: PostScript name,
	 *         "legacy" family name (nameID 1; e.g. "Inter SemiBold"),
	 *         "legacy" subfamily name (nameID 2; e.g. "Regular" or "Bold Italic") and
	 *         CoreText family name (usually typographic family name nameID 16; e.g. "Inter");
	 *         or {@code null} on failure
	 * @since 3.8.1
	 */
	public native static String[] registerFont( String fontPath );

	/**
	 * Unregisters a font file previously registered with {@link #registerFont(String)}.
	 *
	 * @since 3.8.1
	 */
	public native static boolean unregisterFont( String fontPath );

	/**
	 * Returns information about an available font with the given PostScript name.
	 * Available fonts are installed fonts (and fonts registered with {@link #registerFont(String)}).
	 *
	 * @return five strings: PostScript name, "legacy" family name, "legacy" subfamily name,
	 *         CoreText family name (see {@link #registerFont(String)}) and font file path;
	 *         or {@code null} if font is not available
	 * @since 3.8.1
	 */
	public native static String[] getAvailableFont( String postScriptName );

	/**
	 * Returns information about all available fonts of the given CoreText family.
	 * Available fonts are installed fonts (and fonts registered with {@link #registerFont(String)}).
	 *
	 * @return for each font five strings (see {@link #getAvailableFont(String)});
	 *         or {@code null} on failure
	 * @since 3.8.1
	 */
	public native static String[] getAvailableFontFamily( String familyName );

	/**
	 * Registers a hit-test callback used to decide whether a mouse down event
	 * in a fullWindowContent macOS window's title bar area should behave as caption
	 * (left mouse drag moves the window) instead of being delivered to AWT.
	 * <p>
	 * The window must already use {@code apple.awt.fullWindowContent=true}.
	 * Passing the same window twice replaces the previously registered callback.
	 *
	 * @since 3.8
	 */
	public native static boolean setupFullWindowContentTitleBarCaption( Window window, FullWindowContentTitleBarCaptionCallback callback );

	/**
	 * Removes the callback previously installed with
	 * {@link #setupFullWindowContentTitleBarCaption(Window, FullWindowContentTitleBarCaptionCallback)}.
	 *
	 * @since 3.8
	 */
	public native static boolean removeFullWindowContentTitleBarCaption( Window window );

	/** @since 3.8 */
	public interface FullWindowContentTitleBarCaptionCallback {
		/**
		 * Invoked on the AppKit main thread (not the AWT event dispatching thread)
		 * before the mouse event is dispatched to AWT.
		 * It <b>must not</b> change any component property or layout because this could cause a dead lock.
		 *
		 * @param x x coordinate in AWT window coordinates (origin top-left)
		 * @param y y coordinate in AWT window coordinates (origin top-left)
		 * @return {@code true} if the location should behave as title bar caption
		 *         (i.e. mouse events are not delivered to AWT and left mouse drag moves the window)
		 */
		boolean isTitleBarCaptionAt( int x, int y );
	}


	/** @since 3.7 */
	public static final int
		// NSOpenPanel (extends NSSavePanel)
		FC_canChooseFiles					= 1 << 0,  // default
		FC_canChooseDirectories				= 1 << 1,
		FC_resolvesAliases					= 1 << 2,  // default
		FC_allowsMultipleSelection			= 1 << 3,
		FC_accessoryViewDisclosed			= 1 << 4,
		// NSSavePanel
		FC_showsTagField					= 1 << 8,  // default for Save
		FC_canCreateDirectories				= 1 << 9,  // default for Save
		FC_canSelectHiddenExtension			= 1 << 10,
		FC_showsHiddenFiles					= 1 << 11,
		FC_extensionHidden					= 1 << 12,
		FC_allowsOtherFileTypes				= 1 << 13,
		FC_treatsFilePackagesAsDirectories	= 1 << 14,
		// custom
		FC_showSingleFilterField			= 1 << 24;

	/**
	 * Shows the macOS system file dialogs
	 * <a href="https://developer.apple.com/documentation/appkit/nsopenpanel?language=objc">NSOpenPanel</a> or
	 * <a href="https://developer.apple.com/documentation/appkit/nssavepanel?language=objc">NSSavePanel</a>.
	 * <p>
	 * <b>Note:</b> This method blocks the current thread until the user closes
	 * the file dialog. It is highly recommended to invoke it from a new thread
	 * to avoid blocking the AWT event dispatching thread.
	 *
	 * @param owner the owner of the file dialog; or {@code null}
	 * @param dark appearance of the file dialog: {@code 1} = dark, {@code 0} = light, {@code -1} = default
	 * @param open if {@code true}, shows the open dialog; if {@code false}, shows the save dialog
	 * @param title text displayed at top of save dialog (not used in open dialog); or {@code null}
	 * @param prompt text displayed in default button; or {@code null}
	 * @param message text displayed at top of open/save dialogs; or {@code null}
	 * @param filterFieldLabel text displayed in front of the filter combobox; or {@code null}
	 * @param nameFieldLabel text displayed in front of the filename text field in save dialog (not used in open dialog); or {@code null}
	 * @param nameFieldStringValue user-editable filename currently shown in the name field in save dialog (not used in open dialog); or {@code null}
	 * @param directoryURL current directory shown in the dialog; or {@code null}
	 * @param optionsSet options to set; see {@code FC_*} constants
	 * @param optionsClear options to clear; see {@code FC_*} constants
	 * @param fileTypeIndex the file type that appears as selected (zero-based)
	 * @param fileTypes file types that the dialog can open or save.
	 *        Two or more strings and {@code null} are required for each filter.
	 *        First string is the display name of the filter shown in the combobox (e.g. "Text Files").
	 *        Subsequent strings are the file name extensions (e.g. "txt" or "*"; '.' is not supported).
	 *        {@code null} is required to mark end of filter.
	 * @param retFileTypeIndex returns selected file type (zero-based); array must be have one element
	 * @return file path(s) that the user selected; an empty array if canceled;
	 *         or {@code null} on failures (no dialog shown)
	 *
	 * @since 3.7.1
	 */
	public native static String[] showFileChooser( Window owner, int dark, boolean open,
		String title, String prompt, String message, String filterFieldLabel,
		String nameFieldLabel, String nameFieldStringValue, String directoryURL,
		int optionsSet, int optionsClear, FileChooserCallback callback,
		int fileTypeIndex, String[] fileTypes, int[] retFileTypeIndex );

	/** @since 3.7.1 */
	public interface FileChooserCallback {
		boolean approve( String[] files, int fileTypeIndex, long hwndFileDialog );
	}

	/**
	 * Shows a macOS alert
	 * <a href="https://developer.apple.com/documentation/appkit/nsalert?language=objc">NSAlert</a>.
	 * <p>
	 * For use in {@link FileChooserCallback} only.
	 *
	 * @param hwndParent the parent of the message box
	 * @param alertStyle type of alert being displayed:
	 *        {@link JOptionPane#ERROR_MESSAGE}, {@link JOptionPane#INFORMATION_MESSAGE} or
	 *        {@link JOptionPane#WARNING_MESSAGE}
	 * @param messageText main message of the alert
	 * @param informativeText additional information about the alert; shown below of main message; or {@code null}
	 * @param defaultButton index of the default button, which can be pressed using ENTER key
	 * @param buttons texts of the buttons; if no buttons given the a default "OK" button is shown
	 * @return index of pressed button
	 *
	 * @since 3.7
	 */
	public native static int showMessageDialog( long hwndParent, int alertStyle,
		String messageText, String informativeText, int defaultButton, String... buttons );
}
