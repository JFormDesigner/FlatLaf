/*
 * Copyright 2025 FormDev Software GmbH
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

package com.formdev.flatlaf.util;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Frame;
import java.awt.KeyboardFocusManager;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.filechooser.FileSystemView;
import javax.swing.plaf.basic.BasicFileChooserUI;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatSystemProperties;
import com.formdev.flatlaf.ui.FlatNativeLinuxLibrary;
import com.formdev.flatlaf.ui.FlatNativeMacLibrary;
import com.formdev.flatlaf.ui.FlatNativeWindowsLibrary;

/**
 * Gives access to operating system file dialogs.
 * <p>
 * There are some limitations and incompatibilities to {@link JFileChooser} because
 * operating system file dialogs do not offer all features that {@code JFileChooser} provides.
 * On the other hand, operating system file dialogs offer features out of the box
 * that {@code JFileChooser} do not offer (e.g. ask for overwrite on save).
 * So this class offers only features that are available on all platforms.
 * <p>
 * The API is (mostly) compatible with {@link JFileChooser}.
 * To use this class in existing code, do a string replace from {@code JFileChooser} to {@code SystemFileChooser}.
 * If there are no compile errors, then there is a good chance that it works without further changes.
 * If there are compile errors, then you're using a feature that {@code SystemFileChooser} does not support.
 * <p>
 * Supported platforms are <b>Windows 10+</b>, <b>macOS 10.14+</b> and <b>Linux with GTK 3</b>.
 * {@code JFileChooser} is used on unsupported platforms or if GTK 3 is not installed.
 * <p>
 * {@code SystemFileChooser} requires FlatLaf native libraries (usually contained in flatlaf.jar).
 * If not available or disabled (via {@link FlatSystemProperties#USE_NATIVE_LIBRARY}
 * or {@link FlatSystemProperties#USE_SYSTEM_FILE_CHOOSER}), then {@code JFileChooser} is used.
 * <p>
 * To improve user experience, it is recommended to use a state storage
 * (see {@link #setStateStore(StateStore)}), so that file dialogs open at previously
 * visited folder.
 *
 * <h2>Appearance</h2>
 *
 * On <b>macOS</b> and <b>Linux</b>, the preferred appearance (light or dark) of the system file dialog
 * can be controlled with UI property {@code SystemFileChooser.preferredAppearance}
 * (e.g. {@code UIManager.put( "SystemFileChooser.preferredAppearance", "dark" )}).
 * Possible values are:
 * <ul>
 *   <li>{@code "flatlaf"} (default) - prefer light or dark depending on current FlatLaf theme;
 *       system appearance if current look and feel is not FlatLaf
 *   <li>{@code "light"} - prefer light
 *   <li>{@code "dark"} - prefer dark
 *   <li>{@code "system"} - use operating system appearance
 * </ul>
 * On Windows, the system file dialog always uses the operating system appearance.
 *
 * <h2>Limitations/incompatibilities compared to JFileChooser</h2>
 *
 * <ul>
 *   <li><b>Open File</b> and <b>Select Folder</b> dialogs always warn about not existing files/folders.
 *       The operating system shows a warning dialog to inform the user.
 *       It is not possible to customize that warning dialog.
 *       The file dialog stays open.
 *   <li><b>Save File</b> dialog always asks whether an existing file should be overwritten.
 *       The operating system shows a question dialog to ask the user whether he wants to overwrite the file or not.
 *       If user selects "Yes", the file dialog closes. If user selects "No", the file dialog stays open.
 *       It is not possible to customize that question dialog.
 *   <li><b>Save File</b> dialog does not support multi-selection.
 *   <li>For selection mode {@link #DIRECTORIES_ONLY}, dialog type {@link #SAVE_DIALOG} is ignored.
 *       Operating system file dialogs support folder selection only in "Open" dialogs.
 *   <li>{@link #FILES_AND_DIRECTORIES} is only supported in <b>Open</b> dialogs on <b>macOS</b>.
 *       On Windows and Linux (and in macOS <b>Save</b> dialogs), it behaves like {@link #FILES_ONLY}.
 *   <li>{@link #getSelectedFiles()} returns selected file also in single selection mode.
 *       {@link JFileChooser#getSelectedFiles()} only in multi selection mode.
 *   <li>Only file name extension filters (see {@link FileNameExtensionFilter}) are supported on all platforms.
 *   <li>Pattern filters (see {@link PatternFilter}) are only supported on Windows and Linux, but not on macOS.
 *   <li>If adding choosable file filters and {@link #isAcceptAllFileFilterUsed()} is {@code true},
 *       then the <b>All Files</b> filter is placed at the end of the combobox list
 *       (as usual in current operating systems) and the first choosable filter is selected by default.
 *       {@code JFileChooser}, on the other hand, adds <b>All Files</b> filter
 *       as first item and selects it by default.
 *       Use {@code chooser.addChoosableFileFilter( chooser.getAcceptAllFileFilter() )}
 *       to place <b>All Files</b> filter somewhere else.
 *   <li>Accessory components are not supported.
 *   <li><b>macOS</b>: By default, the user can not navigate into file packages (e.g. applications).
 *       If needed, this can be enabled by setting platform property
 *       {@link #MAC_TREATS_FILE_PACKAGES_AS_DIRECTORIES} to {@code true}.
 *   <li><b>macOS</b>: The file dialog (buttons, warnings, etc.) is shown in English,
 *       even if the macOS system language is different,
 *       unless the application bundle declares the supported languages
 *       in key {@code CFBundleLocalizations} of its {@code Info.plist}
 *       (e.g. {@code <array><string>en</string><string>de</string></array>}).
 *       {@code CFBundleAllowMixedLocalizations} (used by jpackage) is not sufficient.
 *       When running an application with the {@code java} command (not bundled),
 *       the file dialog is always in English.
 *       This is a macOS limitation. There is no API to change the language of file dialogs.
 *       (issue #1121)
 *   <li>If no "current directory" is specified, then {@code JFileChooser} always opens
 *       the users "Documents" folder (on Windows) or "Home" folder (on macOS and Linux).<br>
 *       {@code SystemFileChooser} does the same when first shown, but then remembers
 *       last visited folder (either in memory or in a {@link StateStore}) and
 *       re-uses that folder when {@code SystemFileChooser} is shown again.
 * </ul>
 *
 * @author Karl Tauber
 * @since 3.7
 */
public class SystemFileChooser
{
	/** @see JFileChooser#OPEN_DIALOG */
	public static final int OPEN_DIALOG = JFileChooser.OPEN_DIALOG;

	/** @see JFileChooser#SAVE_DIALOG */
	public static final int SAVE_DIALOG = JFileChooser.SAVE_DIALOG;

	/** @see JFileChooser#CANCEL_OPTION */
	public static final int CANCEL_OPTION = JFileChooser.CANCEL_OPTION;

	/** @see JFileChooser#APPROVE_OPTION */
	public static final int APPROVE_OPTION = JFileChooser.APPROVE_OPTION;

	/** @see JFileChooser#FILES_ONLY */
	public static final int FILES_ONLY = JFileChooser.FILES_ONLY;

	/** @see JFileChooser#DIRECTORIES_ONLY */
	public static final int DIRECTORIES_ONLY = JFileChooser.DIRECTORIES_ONLY;

	/**
	 * Allows selecting files and directories.
	 * Only supported in <b>Open</b> dialogs on <b>macOS</b>.
	 * On other platforms (and in macOS <b>Save</b> dialogs), behaves like {@link #FILES_ONLY}.
	 *
	 * @see JFileChooser#FILES_AND_DIRECTORIES
	 * @since 3.8
	 */
	public static final int FILES_AND_DIRECTORIES = JFileChooser.FILES_AND_DIRECTORIES;

	private int dialogType = OPEN_DIALOG;
	private String dialogTitle;
	private String approveButtonText;
	private int approveButtonMnemonic = 0;
	private int fileSelectionMode = FILES_ONLY;
	private boolean multiSelection;
	private boolean useFileHiding = true;

	private File currentDirectory;
	private File selectedFile;
	private File[] selectedFiles;

	private final ArrayList<FileFilter> filters = new ArrayList<>();
	private FileFilter fileFilter;
	private AcceptAllFileFilter acceptAllFileFilter;
	private boolean useAcceptAllFileFilter = true;

	/**
	 * If {@code fc.addChoosableFileFilter(fc.getAcceptAllFileFilter())} is invoked from user code,
	 * then this flag is set to {@code false} and subsequent invocations of {@code fc.addChoosableFileFilter(...)}
	 * no longer insert added filters before the "All Files" filter.
	 * This allows custom ordering the "All Files" filter.
	 */
	private boolean keepAcceptAllAtEnd = true;

	private ApproveCallback approveCallback;
	private int approveResult = APPROVE_OPTION;


	/**
	 * <b>Windows</b>: Text displayed in front of the filename text field.
	 * Value type must be {@link String}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String WINDOWS_FILE_NAME_LABEL = "windows.fileNameLabel";

	/**
	 * <b>Windows</b>: Folder used as a default if there is not a recently used folder value available.
	 * Windows somewhere stores default folder on a per-app basis.
	 * So this is probably used only once when the app opens a file dialog for first time.
	 * Value type must be {@link String}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String WINDOWS_DEFAULT_FOLDER = "windows.defaultFolder";

	/**
	 * <b>Windows</b>: Default extension to be added to file name in save dialog
	 * (without leading period; e.g. {@code "txt"}).
	 * Windows automatically appends an extension to the file name if the user
	 * did not type one. When the user selects another file type, Windows
	 * uses the first extension of that file type.
	 * <p>
	 * If not set, the first extension of the selected {@link FileNameExtensionFilter}
	 * (or of the first {@link FileNameExtensionFilter}) is used, which gives
	 * the same behavior as on macOS.
	 * Set to an empty string to disable automatic appending of extension.
	 * <p>
	 * Value type must be {@link String}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String WINDOWS_DEFAULT_EXTENSION = "windows.defaultExtension";

	/**
	 * <b>macOS</b>: Text displayed at top of open/save dialogs.
	 * Value type must be {@link String}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String MAC_MESSAGE = "mac.message";

	/**
	 * <b>macOS</b>: Text displayed in front of the filter combobox.
	 * Value type must be {@link String}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String MAC_FILTER_FIELD_LABEL = "mac.filterFieldLabel";

	/**
	 * <b>macOS</b>: Text displayed in front of the filename text field in save dialog (not used in open dialog).
	 * Value type must be {@link String}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String MAC_NAME_FIELD_LABEL = "mac.nameFieldLabel";

	/**
	 * <b>macOS</b>: If {@code true}, displays file packages (e.g. applications) as directories
	 * and allows the user to navigate into the file package.
	 * Value type must be {@link Boolean}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String MAC_TREATS_FILE_PACKAGES_AS_DIRECTORIES = "mac.treatsFilePackagesAsDirectories";

	/**
	 * <b>Windows</b>: Low-level options to set. See {@code FOS_*} constants in {@link FlatNativeWindowsLibrary}.
	 * Options {@code FOS_PICKFOLDERS}, {@code FOS_ALLOWMULTISELECT} and {@code FOS_FORCESHOWHIDDEN} can not be modified.
	 * Value type must be {@link Integer}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String WINDOWS_OPTIONS_SET = "windows.optionsSet";

	/**
	 * <b>Windows</b>: Low-level options to clear. See {@code FOS_*} constants in {@link FlatNativeWindowsLibrary}.
	 * Options {@code FOS_PICKFOLDERS}, {@code FOS_ALLOWMULTISELECT} and {@code FOS_FORCESHOWHIDDEN} can not be modified.
	 * Value type must be {@link Integer}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String WINDOWS_OPTIONS_CLEAR = "windows.optionsClear";

	/**
	 * <b>macOS</b>: Low-level options to set. See {@code FC_*} constants in {@link FlatNativeMacLibrary}.
	 * Options {@code FC_canChooseFiles}, {@code FC_canChooseDirectories},
	 * {@code FC_allowsMultipleSelection} and {@code FC_showsHiddenFiles} can not be modified.
	 * Value type must be {@link Integer}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String MAC_OPTIONS_SET = "mac.optionsSet";

	/**
	 * <b>macOS</b>: Low-level options to clear. See {@code FC_*} constants in {@link FlatNativeMacLibrary}.
	 * Options {@code FC_canChooseFiles}, {@code FC_canChooseDirectories},
	 * {@code FC_allowsMultipleSelection} and {@code FC_showsHiddenFiles} can not be modified.
	 * Value type must be {@link Integer}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String MAC_OPTIONS_CLEAR = "mac.optionsClear";

	/**
	 * <b>Linux</b>: Low-level options to set. See {@code FC_*} constants in {@link FlatNativeLinuxLibrary}.
	 * Options {@code FC_select_folder}, {@code FC_select_multiple} and {@code FC_show_hidden} can not be modified.
	 * Value type must be {@link Integer}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String LINUX_OPTIONS_SET = "linux.optionsSet";

	/**
	 * <b>Linux</b>: Low-level options to clear. See {@code FC_*} constants in {@link FlatNativeLinuxLibrary}.
	 * Options {@code FC_select_folder}, {@code FC_select_multiple} and {@code FC_show_hidden} can not be modified.
	 * Value type must be {@link Integer}.
	 * @see #putPlatformProperty(String, Object)
	 */
	public static final String LINUX_OPTIONS_CLEAR = "linux.optionsClear";

	private Map<String, Object> platformProperties;

	private static final StateStore inMemoryStateStore = new StateStore() {
		private final Map<String, String> state = new HashMap<>();

		@Override
		public String get( String key, String def ) {
//			System.out.println( "mem GET " + key + " = " + state.getOrDefault( key, def ) );
			return state.getOrDefault( key, def );
		}

		@Override
		public void put( String key, String value ) {
//			System.out.println( "mem PUT " + key + " = " + value );
			if( value != null )
				state.put( key, value );
			else
				state.remove( key );
		}
	};

	private static StateStore stateStore;
	private String stateStoreID;

	/** @see JFileChooser#JFileChooser() */
	public SystemFileChooser() {
		this( (File) null );
	}

	/** @see JFileChooser#JFileChooser(String) */
	public SystemFileChooser( String currentDirectoryPath ) {
		this( (currentDirectoryPath != null)
			? FileSystemView.getFileSystemView().createFileObject( currentDirectoryPath )
			: null );
	}

	/** @see JFileChooser#JFileChooser(File) */
	public SystemFileChooser( File currentDirectory ) {
		setCurrentDirectory( currentDirectory );

		addChoosableFileFilter( getAcceptAllFileFilter() );
		keepAcceptAllAtEnd = true;
	}

	/** @see JFileChooser#showOpenDialog(Component) */
	public int showOpenDialog( Component parent ) {
		setDialogType( OPEN_DIALOG );
		return showDialogImpl( parent );
	}

	/** @see JFileChooser#showSaveDialog(Component) */
	public int showSaveDialog( Component parent ) {
		setDialogType( SAVE_DIALOG );
		return showDialogImpl( parent );
	}

	/** @see JFileChooser#showDialog(Component, String) */
	public int showDialog( Component parent, String approveButtonText ) {
		if( approveButtonText != null )
			setApproveButtonText( approveButtonText );
		return showDialogImpl( parent );
	}

	/** @see JFileChooser#getDialogType() */
	public int getDialogType() {
		return dialogType;
	}

	/** @see JFileChooser#setDialogType(int) */
	public void setDialogType( int dialogType ) {
		if( dialogType != OPEN_DIALOG && dialogType != SAVE_DIALOG )
			throw new IllegalArgumentException( "Invalid dialog type " + dialogType );

		this.dialogType = dialogType;
	}

	/** @see JFileChooser#getDialogTitle() */
	public String getDialogTitle() {
		return dialogTitle;
	}

	/** @see JFileChooser#setDialogTitle(String) */
	public void setDialogTitle( String dialogTitle ) {
		this.dialogTitle = dialogTitle;
	}

	/** @see JFileChooser#getApproveButtonText() */
	public String getApproveButtonText() {
		return approveButtonText;
	}

	/** @see JFileChooser#setApproveButtonText(String) */
	public void setApproveButtonText( String approveButtonText ) {
		this.approveButtonText = approveButtonText;
	}

	/** @see JFileChooser#getApproveButtonMnemonic() */
	public int getApproveButtonMnemonic() {
		return approveButtonMnemonic;
	}

	/** @see JFileChooser#setApproveButtonMnemonic(int) */
	public void setApproveButtonMnemonic( int mnemonic ) {
		approveButtonMnemonic = mnemonic;
	}

	/** @see JFileChooser#setApproveButtonMnemonic(char) */
	public void setApproveButtonMnemonic( char mnemonic ) {
		int vk = mnemonic;
		if( vk >= 'a' && vk <= 'z' )
			vk -= 'a' - 'A';
		setApproveButtonMnemonic( vk );
	}

	/**
	 * Returns file-selection mode.
	 * Possible values are {@link #FILES_ONLY}, {@link #DIRECTORIES_ONLY}
	 * and {@link #FILES_AND_DIRECTORIES} (macOS only; see there).
	 * Default is {@link #FILES_ONLY}.
	 *
	 * @see JFileChooser#getFileSelectionMode()
	 */
	public int getFileSelectionMode() {
		return fileSelectionMode;
	}

	/**
	 * Sets file-selection mode.
	 * Possible values are {@link #FILES_ONLY}, {@link #DIRECTORIES_ONLY}
	 * and {@link #FILES_AND_DIRECTORIES} (macOS only; see there).
	 *
	 * @see JFileChooser#setFileSelectionMode(int)
	 */
	public void setFileSelectionMode( int fileSelectionMode ) {
		if( fileSelectionMode != FILES_ONLY && fileSelectionMode != DIRECTORIES_ONLY &&
			fileSelectionMode != FILES_AND_DIRECTORIES )
			throw new IllegalArgumentException( "Invalid file selection mode " + fileSelectionMode );

		this.fileSelectionMode = fileSelectionMode;
	}

	/** @see JFileChooser#isFileSelectionEnabled() */
	public boolean isFileSelectionEnabled() {
		return fileSelectionMode == FILES_ONLY || fileSelectionMode == FILES_AND_DIRECTORIES;
	}

	/** @see JFileChooser#isDirectorySelectionEnabled() */
	public boolean isDirectorySelectionEnabled() {
		return fileSelectionMode == DIRECTORIES_ONLY || fileSelectionMode == FILES_AND_DIRECTORIES;
	}

	/** Returns whether only directories can be selected (mode {@link #DIRECTORIES_ONLY}). */
	private boolean isDirectoriesOnly() {
		return fileSelectionMode == DIRECTORIES_ONLY;
	}

	/** @see JFileChooser#isMultiSelectionEnabled() */
	public boolean isMultiSelectionEnabled() {
		return multiSelection;
	}

	/** @see JFileChooser#setMultiSelectionEnabled(boolean) */
	public void setMultiSelectionEnabled( boolean multiSelection ) {
		this.multiSelection = multiSelection;
	}

	/** @see JFileChooser#isFileHidingEnabled() */
	public boolean isFileHidingEnabled() {
		return useFileHiding;
	}

	/** @see JFileChooser#setFileHidingEnabled(boolean) */
	public void setFileHidingEnabled( boolean useFileHiding ) {
		this.useFileHiding = useFileHiding;
	}

	/** @see JFileChooser#getCurrentDirectory() */
	public File getCurrentDirectory() {
		if( currentDirectory == null ) {
			// get current directory from state store
			StateStore store = (stateStore != null) ? stateStore : inMemoryStateStore;
			String path = store.get( buildStateKey( StateStore.KEY_CURRENT_DIRECTORY ), null );
			if( path != null )
				currentDirectory = getTraversableDirectory( FileSystemView.getFileSystemView().createFileObject( path ) );

			// for compatibility with JFileChooser
			if( currentDirectory == null )
				currentDirectory = getTraversableDirectory( FileSystemView.getFileSystemView().getDefaultDirectory() );
		}

		return currentDirectory;
	}

	/** @see JFileChooser#setCurrentDirectory(File) */
	public void setCurrentDirectory( File dir ) {
		currentDirectory = getTraversableDirectory( dir );
	}

	private File getTraversableDirectory( File dir ) {
		if( dir == null )
			return null;

		// make sure to use existing (traversable) directory
		FileSystemView fsv = FileSystemView.getFileSystemView();
		while( dir != null && !fsv.isTraversable( dir ) )
			dir = fsv.getParentDirectory( dir );
		return dir;
	}

	/** @see JFileChooser#getSelectedFile() */
	public File getSelectedFile() {
		return selectedFile;
	}

	/** @see JFileChooser#setSelectedFile(File) */
	public void setSelectedFile( File file ) {
		selectedFile = file;

		// for compatibility with JFileChooser
		if( file != null &&
			file.isAbsolute() &&
			!FileSystemView.getFileSystemView().isParent( getCurrentDirectory(), file ) )
		  setCurrentDirectory( file.getParentFile() );
	}

	/** @see JFileChooser#getSelectedFiles() */
	public File[] getSelectedFiles() {
		return (selectedFiles != null) ? selectedFiles.clone() : new File[0];
	}

	/** @see JFileChooser#setSelectedFiles(File[]) */
	public void setSelectedFiles( File[] selectedFiles ) {
		if( selectedFiles != null && selectedFiles.length > 0 ) {
			this.selectedFiles = selectedFiles.clone();
			setSelectedFile( selectedFiles[0] );
		} else {
			this.selectedFiles = null;
			setSelectedFile( null );
		}
	}

	/** @see JFileChooser#getChoosableFileFilters() */
	public FileFilter[] getChoosableFileFilters() {
		return filters.toArray( new FileFilter[filters.size()] );
	}

	/** @see JFileChooser#addChoosableFileFilter(javax.swing.filechooser.FileFilter) */
	public void addChoosableFileFilter( FileFilter filter ) {
		if( filter == getAcceptAllFileFilter() )
			keepAcceptAllAtEnd = false;

		if( filter == null || filters.contains( filter ) )
			return;

		checkSupportedFileFilter( filter );

		// either insert filter before "All Files" filter, or append to the end
		int size = filters.size();
		if( keepAcceptAllAtEnd && size > 0 && (filters.get( size - 1 ) == getAcceptAllFileFilter()) )
			filters.add( size - 1, filter );
		else
			filters.add( filter );

		// initialize current filter
		if( fileFilter == null || (filters.size() == 2 && filters.get( 1 ) == getAcceptAllFileFilter()) )
			setFileFilter( filter );
	}

	/** @see JFileChooser#removeChoosableFileFilter(javax.swing.filechooser.FileFilter) */
	public boolean removeChoosableFileFilter( FileFilter filter ) {
		if( !filters.remove( filter ) )
			return false;

		// update current filter if necessary
		if( filter == getFileFilter() ) {
			if( isAcceptAllFileFilterUsed() && filter != getAcceptAllFileFilter() )
				setFileFilter( getAcceptAllFileFilter() );
			else
				setFileFilter( !filters.isEmpty() ? filters.get( 0 ) : null );
		}

		return true;
	}

	/** @see JFileChooser#resetChoosableFileFilters() */
	public void resetChoosableFileFilters() {
		filters.clear();
		setFileFilter( null );
		if( isAcceptAllFileFilterUsed() ) {
			addChoosableFileFilter( getAcceptAllFileFilter() );
			keepAcceptAllAtEnd = true;
		}
	}

	/** @see JFileChooser#getAcceptAllFileFilter() */
	public FileFilter getAcceptAllFileFilter() {
		if( acceptAllFileFilter == null )
			acceptAllFileFilter = new AcceptAllFileFilter();
		return acceptAllFileFilter;
	}

	/** @see JFileChooser#isAcceptAllFileFilterUsed() */
	public boolean isAcceptAllFileFilterUsed() {
		return useAcceptAllFileFilter;
	}

	/** @see JFileChooser#setAcceptAllFileFilterUsed(boolean) */
	public void setAcceptAllFileFilterUsed( boolean acceptAll ) {
		useAcceptAllFileFilter = acceptAll;

		removeChoosableFileFilter( getAcceptAllFileFilter() );
		if( acceptAll ) {
			addChoosableFileFilter( getAcceptAllFileFilter() );
			keepAcceptAllAtEnd = true;
		}
	}

	/** @see JFileChooser#getFileFilter() */
	public FileFilter getFileFilter() {
		return fileFilter;
	}

	/** @see JFileChooser#setFileFilter(javax.swing.filechooser.FileFilter) */
	public void setFileFilter( FileFilter filter ) {
		checkSupportedFileFilter( filter );

		this.fileFilter = filter;
	}

	private void checkSupportedFileFilter( FileFilter filter ) throws IllegalArgumentException {
		if( filter == null ||
			filter instanceof FileNameExtensionFilter ||
			filter instanceof PatternFilter ||
			filter instanceof AcceptAllFileFilter )
		  return;

		throw new IllegalArgumentException( "Filter class not supported: " + filter.getClass().getName() );
	}

	private List<FileFilter> getFiltersForDialog() {
		// has only accept-all filter
		if( filters.size() == 1 &&
			filters.get( 0 ) == getAcceptAllFileFilter() &&
			(fileFilter == getAcceptAllFileFilter() || fileFilter == null) )
		  return new ArrayList<>();

		// check whether current filter is already in list
		if( (fileFilter != null && filters.contains( fileFilter )) || fileFilter == null )
			return filters;

		// add current file filter to list
		List<FileFilter> filters2 = new ArrayList<>( filters );
		filters2.add( 0, fileFilter );
		return filters2;
	}

	private void updateFileFilter( List<FileFilter> filters, int index ) {
		if( index >= 0 && index < filters.size() )
			setFileFilter( filters.get( index ) );
	}

	public ApproveCallback getApproveCallback() {
		return approveCallback;
	}

	/**
	 * Sets a callback that is invoked when user presses "OK" button (or double-clicks a file).
	 * The file dialog is still open.
	 * If the callback returns {@link #CANCEL_OPTION}, then the file dialog stays open.
	 * If it returns {@link #APPROVE_OPTION} (or any value other than {@link #CANCEL_OPTION}),
	 * the file dialog is closed and the {@code show...Dialog()} methods return that value.
	 * <p>
	 * The callback has two parameters:
	 * <ul>
	 *   <li>{@code File[] selectedFiles} - one or more selected files
	 *   <li>{@code ApproveContext context} - context object that provides additional methods
	 * </ul>
	 *
	 * <pre>{@code
	 * chooser.setApproveCallback( (selectedFiles, context) -> {
	 *     // do something
	 *     return SystemFileChooser.APPROVE_OPTION; // or SystemFileChooser.CANCEL_OPTION
	 * } );
	 * }</pre>
	 *
	 * or
	 *
	 * <pre>{@code
	 * chooser.setApproveCallback( this::approveCallback );
	 *
	 * ...
	 *
	 * private boolean approveCallback( File[] selectedFiles, ApproveContext context ) {
	 *     // do something
	 *     return SystemFileChooser.APPROVE_OPTION; // or SystemFileChooser.CANCEL_OPTION
	 * }
	 * }</pre>
	 *
	 * <b>WARNING:</b> Do not show a Swing dialog from within the callback. This will not work!
	 * <p>
	 * Instead, use {@link ApproveContext#showMessageDialog(int, String, String, int, String...)},
	 * which shows a modal system message dialog as child of the file dialog.
	 *
	 * <pre>{@code
	 * chooser.setApproveCallback( (selectedFiles, context) -> {
	 *     if( !selectedFiles[0].getName().startsWith( "blabla" ) ) {
	 *         context.showMessageDialog( JOptionPane.WARNING_MESSAGE,
	 *             "File name must start with 'blabla' :)", null, 0 );
	 *         return SystemFileChooser.CANCEL_OPTION;
	 *     }
	 *     return SystemFileChooser.APPROVE_OPTION;
	 * } );
	 * }</pre>
	 *
	 * @see ApproveContext
	 * @see JFileChooser#approveSelection()
	 */
	public void setApproveCallback( ApproveCallback approveCallback ) {
		this.approveCallback = approveCallback;
	}

	@SuppressWarnings( "unchecked" )
	public <T> T getPlatformProperty( String key ) {
		return (platformProperties != null) ? (T) platformProperties.get( key ) : null;
	}

	/**
	 * Set a platform specific file dialog property.
	 * <p>
	 * For supported properties see {@code WINDOWS_}, {@code MAC_} and {@code LINUX_} constants in this class.
	 *
	 * <pre>{@code
	 * chooser.putPlatformProperty( SystemFileChooser.WINDOWS_FILE_NAME_LABEL, "My filename label:" );
	 * chooser.putPlatformProperty( SystemFileChooser.MAC_TREATS_FILE_PACKAGES_AS_DIRECTORIES, true );
	 * chooser.putPlatformProperty( SystemFileChooser.LINUX_OPTIONS_CLEAR,
	 *     FlatNativeLinuxLibrary.FC_create_folders | FlatNativeLinuxLibrary.FC_do_overwrite_confirmation );
	 * }</pre>
	 */
	public void putPlatformProperty( String key, Object value ) {
		if( platformProperties == null )
			platformProperties = new HashMap<>();

		if( value != null )
			platformProperties.put( key, value );
		else
			platformProperties.remove( key );
	}

	private int getPlatformOptions( String key, int optionsBlocked ) {
		Object value = getPlatformProperty( key );
		return (value instanceof Integer) ? (Integer) value & ~optionsBlocked : 0;
	}

	/**
	 * Returns state storage used to persist file chooser state (e.g. last used directory).
	 * Or {@code null} if there is no state storage (the default).
	 */
	public static StateStore getStateStore() {
		return stateStore;
	}

	/**
	 * Sets state storage used to persist file chooser state (e.g. last used directory).
	 */
	public static void setStateStore( StateStore stateStore ) {
		SystemFileChooser.stateStore = stateStore;
	}

	/**
	 * Returns the ID used to prefix keys in state storage. Or {@code null} (the default).
	 */
	public String getStateStoreID() {
		return stateStoreID;
	}

	/**
	 * Sets the ID used to prefix keys in state storage. Or {@code null} (the default).
	 * <p>
	 * By specifying an ID, an application can have different persisted states
	 * for different kinds of file dialogs within the application. E.g. Import/Export
	 * file dialogs could use a different ID then Open/Save file dialogs.
	 */
	public void setStateStoreID( String stateStoreID ) {
		this.stateStoreID = stateStoreID;
	}

	private String buildStateKey( String key ) {
		return (stateStoreID != null) ? stateStoreID + '.' + key : key;
	}

	private int showDialogImpl( Component parent ) {
		if( !EventQueue.isDispatchThread() )
			throw new IllegalStateException( "Must be invoked from the AWT/Swing event dispatch thread" );

		Window owner = (parent instanceof Window)
			? (Window) parent
			: (parent != null) ? SwingUtilities.windowForComponent( parent ) : null;
		if( owner == null )
			owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();

		approveResult = APPROVE_OPTION;
		File[] files = getProvider().showDialog( owner, this );
		setSelectedFiles( files );
		if( files == null )
			return CANCEL_OPTION;

		// remember current directory in state store
		File currentDirectory = getCurrentDirectory();
		StateStore store = (stateStore != null) ? stateStore : inMemoryStateStore;
		store.put( buildStateKey( StateStore.KEY_CURRENT_DIRECTORY ),
			(currentDirectory != null) ? currentDirectory.getAbsolutePath() : null );

		return approveResult;
	}

	private FileChooserProvider getProvider() {
		if( !FlatSystemProperties.getBoolean( FlatSystemProperties.USE_SYSTEM_FILE_CHOOSER, true ) ||
				SystemInfo.isProjector || SystemInfo.isWebswing || SystemInfo.isWinPE )
			return new SwingFileChooserProvider();

		if( SystemInfo.isWindows_10_orLater && FlatNativeWindowsLibrary.isLoaded() )
			return new WindowsFileChooserProvider();
		else if( SystemInfo.isMacOS && FlatNativeMacLibrary.isLoaded() )
			return new MacFileChooserProvider();
		else if( SystemInfo.isLinux && FlatNativeLinuxLibrary.isLoaded() &&
				FlatNativeLinuxLibrary.isGtk3Available() &&
				!Toolkit.getDefaultToolkit().getClass().getName().endsWith( ".WLToolkit" ) )
			return new LinuxFileChooserProvider();
		else // unknown platform or FlatLaf native library not loaded
			return new SwingFileChooserProvider();
	}

	//---- interface FileChooserProvider --------------------------------------

	private interface FileChooserProvider {
		File[] showDialog( Window owner, SystemFileChooser fc );
	}

	//---- class SystemFileChooserProvider ------------------------------------

	private static abstract class SystemFileChooserProvider
		implements FileChooserProvider
	{
		@Override
		public File[] showDialog( Window owner, SystemFileChooser fc ) {
			// if there is no displayable window, then AWT's auto-shutdown feature
			// quits our secondary event loop (see below) immediately
			// https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/doc-files/AWTThreadIssues.html#Autoshutdown
			Window dummyWindow = null;
			if( !hasDisplayableWindow( owner ) ) {
				// create a (not visible) displayable window to avoid AWT auto-shutdown
				dummyWindow = new Window( (Frame) null );
				dummyWindow.addNotify();
			}

			AtomicReference<String[]> filenamesRef = new AtomicReference<>();
			InputBlockingEventQueue queue = InputBlockingEventQueue.install();

			try {
				// create secondary event look and invoke system file dialog on a new thread
				SecondaryLoop secondaryLoop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
				new Thread( () -> {
					try {
						filenamesRef.set( showSystemDialog( owner, fc ) );
					} finally {
						// stop blocking input events as soon as the system file dialog is closed;
						// if a modal dialog was shown while the file dialog was open
						// (e.g. from a drop handler when dragging a file from the file dialog
						// into the application), secondaryLoop.enter() does not return before
						// that modal dialog is closed, and the modal dialog must be usable
						if( queue != null )
							queue.stopBlocking();
						secondaryLoop.exit();
					}
				}, "FlatLaf SystemFileChooser" ).start();

				// enter secondary loop, which waits until system file dialog is closed
				secondaryLoop.enter();
			} finally {
				if( queue != null )
					queue.uninstall();
			}

			// dispose dummy window to allow AWT to auto-shutdown
			if( dummyWindow != null )
				dummyWindow.dispose();

			String[] filenames = filenamesRef.get();

			// fallback to Swing file chooser if system file dialog failed or is not available
			if( filenames == null )
				return new SwingFileChooserProvider().showDialog( owner, fc );

			// canceled?
			if( filenames.length == 0 )
				return null;

			// convert file names to file objects
			return filenames2files( filenames );
		}

		abstract String[] showSystemDialog( Window owner, SystemFileChooser fc );

		int getLafDark() {
			String appearance = UIManager.getString( "SystemFileChooser.preferredAppearance" );
			if( appearance != null ) {
				switch( appearance ) {
					case "light":	return 0;
					case "dark":	return 1;
					case "system":	return -1;
					case "flatlaf":	break;
				}
			}

			LookAndFeel laf = UIManager.getLookAndFeel();
			return (laf instanceof FlatLaf)
				? (((FlatLaf)laf).isDark() ? 1 : 0)
				: -1;
		}

		boolean invokeApproveCallback( SystemFileChooser fc, String[] files, ApproveContext context ) {
			if( files == null || files.length == 0 )
				return false; // should never happen

			ApproveCallback approveCallback = fc.getApproveCallback();
			int result = approveCallback.approve( filenames2files( files ), context );
			if( result == CANCEL_OPTION )
				return false;

			fc.approveResult = result;
			return true;
		}

		private static File[] filenames2files( String[] filenames ) {
			FileSystemView fsv = FileSystemView.getFileSystemView();
			File[] files = new File[filenames.length];
			for( int i = 0; i < filenames.length; i++ )
				files[i] = fsv.createFileObject( filenames[i] );
			return files;
		}

		private static boolean hasDisplayableWindow( Window owner ) {
			if( owner != null && owner.isDisplayable() )
				return true;

			for( Window window : Window.getWindows() ) {
				if( window.isDisplayable() )
					return true;
			}
			return false;
		}

		//---- class InputBlockingEventQueue ----------------------------------

		/**
		 * Used while system file dialog is displayed to block some Swing events.
		 * This is similar to what Swing does when showing modal dialogs.
		 * See class {@code java.awt.ModalEventFilter}.
		 * <p>
		 * Without this, it would be possible for the user to e.g. press some
		 * shortcut keys during creation of system file dialog, which is done
		 * on another thread, and open additional dialogs.
		 * E.g. press Ctrl+O twice, could open two file dialogs.
		 */
		private static class InputBlockingEventQueue
			extends EventQueue
		{
			private static boolean problemLogged;

			private volatile boolean blocking = true;
			private int dropDispatchDepth; // only accessed on EDT

			static InputBlockingEventQueue install() {
				InputBlockingEventQueue queue = new InputBlockingEventQueue();

				try {
					Toolkit toolkit = Toolkit.getDefaultToolkit();
					toolkit.getSystemEventQueue().push( queue );

					// check whether push() worked
					// (e.g. SWTSwing uses own event queue that does not support push())
					if( toolkit.getSystemEventQueue() != queue ) {
						logEventQueuePushProblem( null );
						return null;
					}

					return queue;
				} catch( RuntimeException ex ) {
					// catch runtime exception from EventQueue.push()
					logEventQueuePushProblem( ex );
					return null;
				}
			}

			private static void logEventQueuePushProblem( Throwable t ) {
				if( problemLogged )
					return;
				problemLogged = true;

				LoggingFacade.INSTANCE.logSevere( "FlatLaf: Failed to push input-blocking event queue.", t );
			}

			void uninstall() {
				super.pop();
			}

			void stopBlocking() {
				blocking = false;
			}

			@Override
			protected void dispatchEvent( AWTEvent event ) {
				// Never block drag-and-drop events (class sun.awt.dnd.SunDropTargetEvent,
				// which extends MouseEvent and uses mouse event IDs).
				// The toolkit thread (e.g. AppKit thread on macOS) waits until those events
				// are dispatched, and blocking them would hang the application
				// (e.g. when dragging a file from the system file dialog into an application window).
				//
				// Also do not block any events while the application handles a drop.
				// The drop handler may show a modal dialog (e.g. asking how to add dropped files).
				// On macOS, the system file dialog can not return before the drop is completed
				// (the AppKit thread waits for it), so the modal dialog must stay usable,
				// even after the file dialog was closed.
				if( isDropTargetEvent( event ) ) {
					dropDispatchDepth++;
					try {
						super.dispatchEvent( event );
					} finally {
						dropDispatchDepth--;
					}
					return;
				}

				if( !blocking || dropDispatchDepth > 0 ) {
					super.dispatchEvent( event );
					return;
				}

				int eventID = event.getID();
				if( (eventID >= MouseEvent.MOUSE_FIRST && eventID <= MouseEvent.MOUSE_LAST) ||
					(eventID >= KeyEvent.KEY_FIRST && eventID <= KeyEvent.KEY_LAST) ||
					(eventID >= ActionEvent.ACTION_FIRST && eventID <= ActionEvent.ACTION_LAST) )
				{
//					System.out.println( "BLOCKED " + event );
					return;
				}

				super.dispatchEvent( event );
			}

			private static boolean isDropTargetEvent( AWTEvent event ) {
				for( Class<?> cls = event.getClass(); cls != null && cls != MouseEvent.class; cls = cls.getSuperclass() ) {
					if( cls.getName().equals( "sun.awt.dnd.SunDropTargetEvent" ) )
						return true;
				}
				return false;
			}
		}
	}

	//---- class WindowsFileChooserProvider -----------------------------------

	private static class WindowsFileChooserProvider
		extends SystemFileChooserProvider
	{
		@Override
		String[] showSystemDialog( Window owner, SystemFileChooser fc ) {
			boolean open = (fc.getDialogType() == OPEN_DIALOG);
			String approveButtonText = fc.getApproveButtonText();
			int approveButtonMnemonic = fc.getApproveButtonMnemonic();
			String fileName = null;
			String folder = null;
			String saveAsItem = null;

			// approve button text and mnemonic
			if( approveButtonText != null ) {
				approveButtonText = approveButtonText.replace( "&", "&&" );
				if( approveButtonMnemonic > 0 ) {
					int mnemonicIndex = approveButtonText.toUpperCase( Locale.ENGLISH ).indexOf( approveButtonMnemonic );
					if( mnemonicIndex >= 0 ) {
						approveButtonText = approveButtonText.substring( 0, mnemonicIndex )
							+ '&' + approveButtonText.substring( mnemonicIndex );
					}
				}
			}

			// paths
			File currentDirectory = fc.getCurrentDirectory();
			File selectedFile = fc.getSelectedFile();
			if( selectedFile != null ) {
				if( selectedFile.exists() && !open )
					saveAsItem = selectedFile.getAbsolutePath();
				else {
					fileName = selectedFile.getName();
					folder = selectedFile.getParent();
				}
			} else if( currentDirectory != null )
				folder = currentDirectory.getAbsolutePath();

			// options
			int optionsBlocked = FlatNativeWindowsLibrary.FOS_PICKFOLDERS
				| FlatNativeWindowsLibrary.FOS_ALLOWMULTISELECT
				| FlatNativeWindowsLibrary.FOS_FORCESHOWHIDDEN
				| FlatNativeWindowsLibrary.FOS_FORCEFILESYSTEM
				| FlatNativeWindowsLibrary.FOS_NOCHANGEDIR;
			int optionsSet = fc.getPlatformOptions( WINDOWS_OPTIONS_SET, optionsBlocked )
				| FlatNativeWindowsLibrary.FOS_FORCEFILESYSTEM	// don't allow choosing "This PC" in "Select Folder" dialog
				| FlatNativeWindowsLibrary.FOS_NOCHANGEDIR;
			int optionsClear = fc.getPlatformOptions( WINDOWS_OPTIONS_CLEAR, optionsBlocked );
			if( (optionsClear & FlatNativeWindowsLibrary.FOS_OVERWRITEPROMPT) == 0 )
				optionsSet |= FlatNativeWindowsLibrary.FOS_OVERWRITEPROMPT;
			if( fc.isDirectoriesOnly() ) // FILES_AND_DIRECTORIES is mapped to FILES_ONLY
				optionsSet |= FlatNativeWindowsLibrary.FOS_PICKFOLDERS;
			if( fc.isMultiSelectionEnabled() )
				optionsSet |= FlatNativeWindowsLibrary.FOS_ALLOWMULTISELECT;
			if( !fc.isFileHidingEnabled() )
				optionsSet |= FlatNativeWindowsLibrary.FOS_FORCESHOWHIDDEN;

			// filter
			int fileTypeIndex = 0;
			ArrayList<String> fileTypes = new ArrayList<>();
			ArrayList<FileFilter> fileTypeFilters = new ArrayList<>();
			if( !fc.isDirectoriesOnly() ) {
				List<FileFilter> filters = fc.getFiltersForDialog();
				if( !filters.isEmpty() ) {
					fileTypeIndex = filters.indexOf( fc.getFileFilter() );
					for( FileFilter filter : filters ) {
						if( filter instanceof FileNameExtensionFilter ) {
							fileTypes.add( filter.getDescription() );
							fileTypes.add( "*." + String.join( ";*.", ((FileNameExtensionFilter)filter).getExtensions() ) );
							fileTypeFilters.add( filter );
						} else if( filter instanceof PatternFilter ) {
							fileTypes.add( filter.getDescription() );
							fileTypes.add( String.join( ";", ((PatternFilter)filter).getPatterns() ) );
							fileTypeFilters.add( filter );
						} else if( filter instanceof AcceptAllFileFilter ) {
							fileTypes.add( filter.getDescription() );
							fileTypes.add( "*.*" );
							fileTypeFilters.add( filter );
						}
					}
				}

				// if there are no file types
				// - for Save dialog add "All Files", otherwise Windows would show an empty "Save as type" combobox
				// - for Open dialog, Windows hides the combobox
				if( !open && fileTypes.isEmpty() ) {
					fileTypes.add( fc.getAcceptAllFileFilter().getDescription() );
					fileTypes.add( "*.*" );
				}
			}

			// default extension
			String defaultExtension = fc.getPlatformProperty( WINDOWS_DEFAULT_EXTENSION );
			if( defaultExtension == null && !open && !fc.isDirectoriesOnly() )
				defaultExtension = getDefaultExtension( fc.getFileFilter(), fileTypeFilters );
			else if( defaultExtension != null && defaultExtension.isEmpty() )
				defaultExtension = null; // empty string disables appending extension

			// callback
			FlatNativeWindowsLibrary.FileChooserCallback callback = (fc.getApproveCallback() != null)
				? (files, fileTypeIndex2, hwndFileDialog) -> {
					fc.updateFileFilter( fileTypeFilters, fileTypeIndex2 );
					return invokeApproveCallback( fc, files, new WindowsApproveContext( hwndFileDialog ) );
				} : null;

			// show system file dialog
			int[] retFileTypeIndex = { -1 };
			String[] result = FlatNativeWindowsLibrary.showFileChooser( owner, open,
				fc.getDialogTitle(), approveButtonText,
				fc.getPlatformProperty( WINDOWS_FILE_NAME_LABEL ),
				fileName, folder, saveAsItem,
				fc.getPlatformProperty( WINDOWS_DEFAULT_FOLDER ),
				defaultExtension,
				optionsSet, optionsClear, callback,
				fileTypeIndex, fileTypes.toArray( new String[fileTypes.size()] ), retFileTypeIndex );
			if( result != null )
				fc.updateFileFilter( fileTypeFilters, retFileTypeIndex[0] );
			return result;
		}

		/**
		 * Returns the first extension of the given selected filter, or if it is not
		 * a {@link FileNameExtensionFilter}, of the first {@link FileNameExtensionFilter}.
		 * <p>
		 * Windows uses this only to enable automatic appending of extension.
		 * When the user selects another file type in the dialog, Windows automatically
		 * uses the first extension of the selected file type.
		 */
		private static String getDefaultExtension( FileFilter selectedFilter, List<FileFilter> filters ) {
			if( selectedFilter instanceof FileNameExtensionFilter ) {
				String[] extensions = ((FileNameExtensionFilter)selectedFilter).getExtensions();
				if( extensions.length > 0 )
					return extensions[0];
			}

			for( FileFilter filter : filters ) {
				if( filter instanceof FileNameExtensionFilter ) {
					String[] extensions = ((FileNameExtensionFilter)filter).getExtensions();
					if( extensions.length > 0 )
						return extensions[0];
				}
			}
			return null;
		}

		//---- class WindowsApproveContext ----

		private static class WindowsApproveContext
			extends ApproveContext
		{
			private final long hwndFileDialog;

			WindowsApproveContext( long hwndFileDialog ) {
				this.hwndFileDialog = hwndFileDialog;
			}

			@Override
			public int showMessageDialog( int messageType, String primaryText,
				String secondaryText, int defaultButton, String... buttons )
			{
				// concat primary and secondary texts
				if( secondaryText != null )
					primaryText = primaryText + "\n\n" + secondaryText;

				// button mnemonics ("&" -> "&&", "__" -> "_", "_" -> "&")
				for( int i = 0; i < buttons.length; i++ )
					buttons[i] = buttons[i].replace( "&", "&&" ).replace( "__", "\u0001" ).replace( '_', '&' ).replace( '\u0001', '_' );

				// use "OK" button if no buttons given
				if( buttons.length == 0 )
					buttons = new String[] { UIManager.getString( "OptionPane.okButtonText", Locale.getDefault() ) };

				return FlatNativeWindowsLibrary.showMessageDialog( hwndFileDialog,
					messageType, null, primaryText, defaultButton, buttons );
			}
		}
	}

	//---- class MacFileChooserProvider ---------------------------------------

	private static class MacFileChooserProvider
		extends SystemFileChooserProvider
	{
		@Override
		public File[] showDialog( Window owner, SystemFileChooser fc ) {
			// fallback to Swing file chooser if PatternFilter is used
			boolean usesPatternFilter = (fc.getFileFilter() instanceof PatternFilter);
			if( !usesPatternFilter ) {
				for( FileFilter filter : fc.getChoosableFileFilters() ) {
					if( filter instanceof PatternFilter ) {
						usesPatternFilter = true;
						break;
					}
				}
			}
			if( usesPatternFilter ) {
				LoggingFacade.INSTANCE.logSevere( "FlatLaf: SystemFileChooser.PatternFilter is not supported on macOS. Using Swing JFileChooser.", null );
				return new SwingFileChooserProvider().showDialog( owner, fc );
			}

			return super.showDialog( owner, fc );
		}

		@Override
		String[] showSystemDialog( Window owner, SystemFileChooser fc ) {
			int dark = getLafDark();
			boolean open = (fc.getDialogType() == OPEN_DIALOG);
			String nameFieldStringValue = null;
			String directoryURL = null;

			// paths
			File currentDirectory = fc.getCurrentDirectory();
			File selectedFile = fc.getSelectedFile();
			if( selectedFile != null ) {
				if( selectedFile.isDirectory() )
					directoryURL = selectedFile.getAbsolutePath();
				else {
					nameFieldStringValue = selectedFile.getName();
					directoryURL = selectedFile.getParent();
				}
			} else if( currentDirectory != null )
				directoryURL = currentDirectory.getAbsolutePath();

			// options
			int optionsBlocked = FlatNativeMacLibrary.FC_canChooseFiles
				| FlatNativeMacLibrary.FC_canChooseDirectories
				| FlatNativeMacLibrary.FC_allowsMultipleSelection
				| FlatNativeMacLibrary.FC_showsHiddenFiles;
			int optionsSet = fc.getPlatformOptions( MAC_OPTIONS_SET, optionsBlocked );
			int optionsClear = fc.getPlatformOptions( MAC_OPTIONS_CLEAR, optionsBlocked );
			if( (optionsClear & FlatNativeMacLibrary.FC_accessoryViewDisclosed) == 0 )
				optionsSet |= FlatNativeMacLibrary.FC_accessoryViewDisclosed;
			if( fc.isDirectoriesOnly() ) {
				optionsSet |= FlatNativeMacLibrary.FC_canChooseDirectories | FlatNativeMacLibrary.FC_canCreateDirectories;
				optionsClear |= FlatNativeMacLibrary.FC_canChooseFiles;
				open = true;
			} else if( fc.getFileSelectionMode() == FILES_AND_DIRECTORIES && open ) {
				// NSOpenPanel supports choosing files and directories at the same time
				// (NSSavePanel does not; there it behaves like FILES_ONLY)
				optionsSet |= FlatNativeMacLibrary.FC_canChooseFiles | FlatNativeMacLibrary.FC_canChooseDirectories;
			}
			if( fc.isMultiSelectionEnabled() )
				optionsSet |= FlatNativeMacLibrary.FC_allowsMultipleSelection;
			if( !fc.isFileHidingEnabled() )
				optionsSet |= FlatNativeMacLibrary.FC_showsHiddenFiles;
			if( Boolean.TRUE.equals( fc.getPlatformProperty( MAC_TREATS_FILE_PACKAGES_AS_DIRECTORIES ) ) )
				optionsSet |= FlatNativeMacLibrary.FC_treatsFilePackagesAsDirectories;

			// filter
			int fileTypeIndex = 0;
			ArrayList<String> fileTypes = new ArrayList<>();
			ArrayList<FileFilter> fileTypeFilters = new ArrayList<>();
			if( !fc.isDirectoriesOnly() ) {
				List<FileFilter> filters = fc.getFiltersForDialog();
				if( !filters.isEmpty() ) {
					fileTypeIndex = filters.indexOf( fc.getFileFilter() );
					for( FileFilter filter : filters ) {
						if( filter instanceof FileNameExtensionFilter ) {
							fileTypes.add( filter.getDescription() );
							for( String ext : ((FileNameExtensionFilter)filter).getExtensions() )
								fileTypes.add( ext );
							fileTypes.add( null );
							fileTypeFilters.add( filter );
						} else if( filter instanceof AcceptAllFileFilter ) {
							fileTypes.add( filter.getDescription() );
							fileTypes.add( "*" );
							fileTypes.add( null );
							fileTypeFilters.add( filter );
						}
					}
				}
			}

			// callback
			FlatNativeMacLibrary.FileChooserCallback callback = (fc.getApproveCallback() != null)
				? (files, fileTypeIndex2, hwndFileDialog) -> {
					fc.updateFileFilter( fileTypeFilters, fileTypeIndex2 );
					return invokeApproveCallback( fc, files, new MacApproveContext( hwndFileDialog ) );
				} : null;

			// show system file dialog
			int[] retFileTypeIndex = { -1 };
			String[] result = FlatNativeMacLibrary.showFileChooser( owner, dark, open,
				fc.getDialogTitle(), fc.getApproveButtonText(),
				fc.getPlatformProperty( MAC_MESSAGE ),
				fc.getPlatformProperty( MAC_FILTER_FIELD_LABEL ),
				fc.getPlatformProperty( MAC_NAME_FIELD_LABEL ),
				nameFieldStringValue, directoryURL, optionsSet, optionsClear, callback,
				fileTypeIndex, fileTypes.toArray( new String[fileTypes.size()] ), retFileTypeIndex );
			if( result != null )
				fc.updateFileFilter( fileTypeFilters, retFileTypeIndex[0] );
			return result;
		}

		//---- class MacApproveContext ----

		private static class MacApproveContext
			extends ApproveContext
		{
			private final long hwndFileDialog;

			MacApproveContext( long hwndFileDialog ) {
				this.hwndFileDialog = hwndFileDialog;
			}

			@Override
			public int showMessageDialog( int messageType, String primaryText,
				String secondaryText, int defaultButton, String... buttons )
			{
				// remove button mnemonics ("__" -> "_", "_" -> "")
				for( int i = 0; i < buttons.length; i++ )
					buttons[i] = buttons[i].replace( "__", "\u0001" ).replace( "_", "" ).replace( "\u0001", "_" );

				return FlatNativeMacLibrary.showMessageDialog( hwndFileDialog,
					messageType, primaryText, secondaryText, defaultButton, buttons );
			}
		}
	}

	//---- class LinuxFileChooserProvider -------------------------------------

	private static class LinuxFileChooserProvider
		extends SystemFileChooserProvider
	{
		@Override
		public File[] showDialog( Window owner, SystemFileChooser fc ) {
			// fallback to Swing file chooser if JavaFX is initialized
			if( isFXinitialized() )
				return new SwingFileChooserProvider().showDialog( owner, fc );

			return super.showDialog( owner, fc );
		}

		@Override
		String[] showSystemDialog( Window owner, SystemFileChooser fc ) {
			int dark = getLafDark();
			boolean open = (fc.getDialogType() == OPEN_DIALOG);
			String approveButtonText = fc.getApproveButtonText();
			int approveButtonMnemonic = fc.getApproveButtonMnemonic();
			String currentName = null;
			String currentFolder = null;

			// approve button text and mnemonic
			if( approveButtonText != null ) {
				approveButtonText = approveButtonText.replace( "_", "__" );
				if( approveButtonMnemonic > 0 ) {
					int mnemonicIndex = approveButtonText.toUpperCase( Locale.ENGLISH ).indexOf( approveButtonMnemonic );
					if( mnemonicIndex >= 0 ) {
						approveButtonText = approveButtonText.substring( 0, mnemonicIndex )
							+ '_' + approveButtonText.substring( mnemonicIndex );
					}
				}
			}

			// paths
			File currentDirectory = fc.getCurrentDirectory();
			File selectedFile = fc.getSelectedFile();
			if( selectedFile != null ) {
				if( selectedFile.isDirectory() )
					currentFolder = selectedFile.getAbsolutePath();
				else {
					currentName = selectedFile.getName();
					currentFolder = selectedFile.getParent();
				}
			} else if( currentDirectory != null )
				currentFolder = currentDirectory.getAbsolutePath();

			// options
			int optionsBlocked = FlatNativeLinuxLibrary.FC_select_folder
				| FlatNativeLinuxLibrary.FC_select_multiple
				| FlatNativeLinuxLibrary.FC_show_hidden;
			int optionsSet = fc.getPlatformOptions( LINUX_OPTIONS_SET, optionsBlocked );
			int optionsClear = fc.getPlatformOptions( LINUX_OPTIONS_CLEAR, optionsBlocked );
			if( (optionsClear & FlatNativeLinuxLibrary.FC_do_overwrite_confirmation) == 0 )
				optionsSet |= FlatNativeLinuxLibrary.FC_do_overwrite_confirmation;
			if( !open && (optionsClear & FlatNativeLinuxLibrary.FC_append_extension) == 0 )
				optionsSet |= FlatNativeLinuxLibrary.FC_append_extension;
			if( fc.isDirectoriesOnly() ) // FILES_AND_DIRECTORIES is mapped to FILES_ONLY
				optionsSet |= FlatNativeLinuxLibrary.FC_select_folder;
			if( fc.isMultiSelectionEnabled() )
				optionsSet |= FlatNativeLinuxLibrary.FC_select_multiple;
			if( !fc.isFileHidingEnabled() )
				optionsSet |= FlatNativeLinuxLibrary.FC_show_hidden;
			else // necessary because GTK seems to be remember last state and re-use it for new file dialogs
				optionsClear |= FlatNativeLinuxLibrary.FC_show_hidden;

			// filter
			int fileTypeIndex = 0;
			ArrayList<String> fileTypes = new ArrayList<>();
			ArrayList<FileFilter> fileTypeFilters = new ArrayList<>();
			if( !fc.isDirectoriesOnly() ) {
				List<FileFilter> filters = fc.getFiltersForDialog();
				if( !filters.isEmpty() ) {
					fileTypeIndex = filters.indexOf( fc.getFileFilter() );
					for( FileFilter filter : filters ) {
						if( filter instanceof FileNameExtensionFilter ) {
							fileTypes.add( filter.getDescription() );
							for( String ext : ((FileNameExtensionFilter)filter).getExtensions() )
								fileTypes.add( "*." + ext ); // native code makes pattern case-insensitive
							fileTypes.add( null );
							fileTypeFilters.add( filter );
						} else if( filter instanceof PatternFilter ) {
							fileTypes.add( filter.getDescription() );
							for( String pattern : ((PatternFilter)filter).getPatterns() )
								fileTypes.add( pattern ); // native code makes pattern case-insensitive
							fileTypes.add( null );
							fileTypeFilters.add( filter );
						} else if( filter instanceof AcceptAllFileFilter ) {
							fileTypes.add( filter.getDescription() );
							fileTypes.add( "*" );
							fileTypes.add( null );
							fileTypeFilters.add( filter );
						}
					}
				}
			}

			// callback
			FlatNativeLinuxLibrary.FileChooserCallback callback = (fc.getApproveCallback() != null)
				? (files, fileTypeIndex2, hwndFileDialog) -> {
					fc.updateFileFilter( fileTypeFilters, fileTypeIndex2 );
					return invokeApproveCallback( fc, files, new LinuxApproveContext( hwndFileDialog ) );
				} : null;

			// show system file dialog
			int[] retFileTypeIndex = { -1 };
			String[] result = FlatNativeLinuxLibrary.showFileChooser( owner, dark, open,
				fc.getDialogTitle(), approveButtonText, currentName, currentFolder,
				optionsSet, optionsClear, callback,
				fileTypeIndex, fileTypes.toArray( new String[fileTypes.size()] ), retFileTypeIndex );
			if( result != null )
				fc.updateFileFilter( fileTypeFilters, retFileTypeIndex[0] );
			return result;
		}


		private static Boolean fxinitialized;

		boolean isFXinitialized() {
			if( fxinitialized != null )
				return fxinitialized;

			// check whether JavaFX is available
			try {
				Class.forName( "javafx.application.Platform", false, getClass().getClassLoader() );
			} catch( ClassNotFoundException ex ) {
				// JavaFX is not available
				fxinitialized = false;
				return fxinitialized;
			}

			// check whether JavaFX is initialized
			try {
				Class<?> cls = Class.forName( "javafx.application.Platform" );
				Method m = cls.getMethod( "runLater", Runnable.class );
				m.invoke( null, (Runnable) () -> {} );
				fxinitialized = true;
				return fxinitialized;
			} catch( InvocationTargetException ex ) {
				if( ex.getCause() instanceof IllegalStateException )
					return false; // JavaFX is available, but not (yet) initialized
			} catch( Throwable ex ) {
				// ignore
			}

			// other error --> assume that JavaFX is not initialized
			fxinitialized = false;
			return fxinitialized;
		}

		//---- class LinuxApproveContext ----

		private static class LinuxApproveContext
			extends ApproveContext
		{
			private final long hwndFileDialog;

			LinuxApproveContext( long hwndFileDialog ) {
				this.hwndFileDialog = hwndFileDialog;
			}

			@Override
			public int showMessageDialog( int messageType, String primaryText,
				String secondaryText, int defaultButton, String... buttons )
			{
				return FlatNativeLinuxLibrary.showMessageDialog( hwndFileDialog,
					messageType, primaryText, secondaryText, defaultButton, buttons );
			}
		}
	}

	//---- class SwingFileChooserProvider -------------------------------------

	private static class SwingFileChooserProvider
		implements FileChooserProvider
	{
		@Override
		public File[] showDialog( Window owner, SystemFileChooser fc ) {
			IdentityHashMap<javax.swing.filechooser.FileFilter, FileFilter> filterMap = new IdentityHashMap<>();

			JFileChooser chooser = new JFileChooser() {
				@Override
				public void approveSelection() {
					File[] files = isMultiSelectionEnabled()
						? getSelectedFiles()
						: new File[] { getSelectedFile() };
					if( files == null || files.length == 0 )
						return; // should never happen

					if( getDialogType() == OPEN_DIALOG || isDirectorySelectionEnabled() ) {
						if( !checkMustExist( this, files ) )
							return;
					} else {
						// SAVE_DIALOG
						// append extension of selected filter (if necessary)
						File file = appendExtension( files[0], getFileFilter() );
						if( file != files[0] ) {
							files[0] = file;
							setSelectedFile( file );
						}

						if( !checkOverwrite( this, files ) )
							return;
					}

					// callback
					ApproveCallback approveCallback = fc.getApproveCallback();
					if( approveCallback != null ) {
						updateFileFilter( fc, this, filterMap );
						int result = approveCallback.approve( files, new SwingApproveContext( this ) );
						if( result == CANCEL_OPTION )
							return;

						fc.approveResult = result;
					}

					super.approveSelection();
				}
			};

			chooser.setDialogType( fc.getDialogType() );
			chooser.setDialogTitle( fc.getDialogTitle() );
			chooser.setApproveButtonText( fc.getApproveButtonText() );
			chooser.setApproveButtonMnemonic( fc.getApproveButtonMnemonic() );
			int fileSelectionMode = fc.getFileSelectionMode();
			if( fileSelectionMode == FILES_AND_DIRECTORIES &&
				(!SystemInfo.isMacOS || fc.getDialogType() != OPEN_DIALOG) )
			  fileSelectionMode = FILES_ONLY;
			chooser.setFileSelectionMode( fileSelectionMode );
			chooser.setMultiSelectionEnabled( fc.isMultiSelectionEnabled() );
			chooser.setFileHidingEnabled( fc.isFileHidingEnabled() );
			chooser.setAcceptAllFileFilterUsed( fc.isAcceptAllFileFilterUsed() );

			// system file dialogs do not support multi-selection for Save File dialogs
			if( chooser.isMultiSelectionEnabled() &&
				chooser.getDialogType() == JFileChooser.SAVE_DIALOG &&
				!chooser.isDirectorySelectionEnabled() )
			  chooser.setMultiSelectionEnabled( false );

			// filter
			if( !fc.isDirectoriesOnly() ) {
				List<FileFilter> filters = fc.getFiltersForDialog();
				if( !filters.isEmpty() ) {
					FileFilter currentFilter = fc.getFileFilter();
					chooser.removeChoosableFileFilter( chooser.getAcceptAllFileFilter() );
					for( FileFilter filter : filters ) {
						javax.swing.filechooser.FileFilter jfilter = convertFilter( filter, chooser );
						if( jfilter == null )
							continue;

						chooser.addChoosableFileFilter( jfilter );
						if( filter == currentFilter )
							chooser.setFileFilter( jfilter );
						filterMap.put( jfilter, filter );
					}
				}
			}

			// paths
			chooser.setCurrentDirectory( fc.getCurrentDirectory() );
			chooser.setSelectedFile( fc.getSelectedFile() );

			// in save dialog, replace extension in name field when user selects another filter
			// (added after initializing filters to ignore initial filter selection)
			if( chooser.getDialogType() == JFileChooser.SAVE_DIALOG && !chooser.isDirectorySelectionEnabled() ) {
				chooser.addPropertyChangeListener( JFileChooser.FILE_FILTER_CHANGED_PROPERTY, e -> {
					replaceExtension( chooser,
						(javax.swing.filechooser.FileFilter) e.getOldValue(),
						(javax.swing.filechooser.FileFilter) e.getNewValue() );
				} );
			}

			// restore window size
			StateStore store = (stateStore != null) ? stateStore : inMemoryStateStore;
			String keyLastWindowSize = fc.buildStateKey( "lastWindowSize" );
			String lastWindowSize = store.get( keyLastWindowSize, null );
			if( lastWindowSize != null ) {
				try( Scanner s = new Scanner( lastWindowSize ) ) {
					int width = UIScale.scale( s.nextInt() );
					int height = UIScale.scale( s.nextInt() );
					Dimension prefSize = chooser.getPreferredSize();
					chooser.setPreferredSize( new Dimension(
						Math.max( width, prefSize.width ),
						Math.max( height, prefSize.height ) ) );
				} catch( RuntimeException ex ) {
					// ignore
				}
			}

			// show dialog
			int result = chooser.showDialog( owner, null );
			updateFileFilter( fc, chooser, filterMap );

			// save window size
			Dimension windowSize = chooser.getSize();
			if( windowSize.width > 0 && windowSize.height > 0 ) {
				store.put( keyLastWindowSize, UIScale.unscale( windowSize.width )
					+ " " + UIScale.unscale( windowSize.height ) );
			}

			if( result != JFileChooser.APPROVE_OPTION )
				return null;

			return chooser.isMultiSelectionEnabled()
				? chooser.getSelectedFiles()
				: new File[] { chooser.getSelectedFile() };
		}

		private javax.swing.filechooser.FileFilter convertFilter( FileFilter filter, JFileChooser chooser ) {
			if( filter instanceof FileNameExtensionFilter ) {
				return new javax.swing.filechooser.FileNameExtensionFilter(
					((FileNameExtensionFilter)filter).getDescription(),
					((FileNameExtensionFilter)filter).getExtensions() );
			} else if( filter instanceof PatternFilter ) {
				return new SwingGlobFilter(
					((PatternFilter)filter).getDescription(),
					((PatternFilter)filter).getPatterns() );
			} else if( filter instanceof AcceptAllFileFilter )
				return chooser.getAcceptAllFileFilter();
			else
				return null;
		}

		private void updateFileFilter( SystemFileChooser fc, JFileChooser chooser,
			IdentityHashMap<javax.swing.filechooser.FileFilter, FileFilter> filterMap )
		{
			FileFilter fileFilter = filterMap.get( chooser.getFileFilter() );
			if( fileFilter != null )
				fc.setFileFilter( fileFilter );
		}

		/**
		 * Appends the first extension of the given filter to the file name,
		 * if the file name does not already end with one of the filter's extensions.
		 * Same behavior as on macOS.
		 */
		private static File appendExtension( File file, javax.swing.filechooser.FileFilter filter ) {
			if( file == null || !(filter instanceof javax.swing.filechooser.FileNameExtensionFilter) )
				return file;

			// get extensions from filter
			String[] extensions = ((javax.swing.filechooser.FileNameExtensionFilter)filter).getExtensions();
			if( extensions.length == 0 )
				return file;

			// check whether filename already has an extension of filter
			String name = file.getName();
			String lowerName = name.toLowerCase( Locale.ENGLISH );
			for( String ext : extensions ) {
				if( lowerName.endsWith( "." + ext.toLowerCase( Locale.ENGLISH ) ) )
					return file;
			}

			// append first extension of filter
			// avoid double dot if file name ends with a dot
			String newName = name.endsWith( "." ) ? name + extensions[0] : name + "." + extensions[0];
			return new File( file.getParentFile(), newName );
		}

		/**
		 * Invoked when the user selects another filter in the save dialog.
		 * Replaces the extension in the name field with the first extension of the new filter
		 * (like the Windows and GTK file dialogs do), if the name matches the previous filter.
		 * E.g. "foo.txt" --> "foo.md" when switching from "*.txt" to "*.md" filter.
		 * Names that do not match the previous filter (e.g. "foo.bak") are not changed.
		 */
		private static void replaceExtension( JFileChooser chooser,
			javax.swing.filechooser.FileFilter oldFilter, javax.swing.filechooser.FileFilter newFilter )
		{
			// both filters must have extensions (e.g. not "All Files")
			if( oldFilter == newFilter ||
				!(oldFilter instanceof javax.swing.filechooser.FileNameExtensionFilter) ||
				!(newFilter instanceof javax.swing.filechooser.FileNameExtensionFilter) )
			  return;

			String[] newExtensions = ((javax.swing.filechooser.FileNameExtensionFilter)newFilter).getExtensions();
			if( newExtensions.length == 0 )
				return;

			// name field text (may contain a relative path)
			if( !(chooser.getUI() instanceof BasicFileChooserUI) )
				return;
			BasicFileChooserUI ui = (BasicFileChooserUI) chooser.getUI();
			String currentName = ui.getFileName();
			if( currentName == null || currentName.isEmpty() )
				return;

			// find longest extension of previous filter that the name ends with
			// (longest to handle extensions containing dots; e.g. "foo.tar.gz" --> "foo.zip")
			int nameStart = Math.max( currentName.lastIndexOf( '/' ), currentName.lastIndexOf( File.separatorChar ) ) + 1;
			String lowerName = currentName.substring( nameStart ).toLowerCase( Locale.ENGLISH );
			int extLength = -1;
			for( String ext : ((javax.swing.filechooser.FileNameExtensionFilter)oldFilter).getExtensions() ) {
				// ext.length() + 1 < name length ignores names that consist only of the extension (e.g. ".txt")
				if( ext.length() > extLength &&
					ext.length() + 1 < lowerName.length() &&
					lowerName.endsWith( "." + ext.toLowerCase( Locale.ENGLISH ) ) )
				  extLength = ext.length();
			}
			if( extLength < 0 )
				return; // name does not match previous filter

			// replace extension
			String base = currentName.substring( 0, currentName.length() - extLength );
			ui.setFileName( base + newExtensions[0] );
		}

		private static boolean checkMustExist( JFileChooser chooser, File[] files ) {
			for( File file : files ) {
				if( !file.exists() ) {
					String title = chooser.getDialogTitle();
					JOptionPane.showMessageDialog( chooser,
						file.getName() + (chooser.isDirectorySelectionEnabled()
							? "\nPath does not exist.\nCheck the path and try again."
							: "\nFile not found.\nCheck the file name and try again."),
						(title != null) ? title : "Open",
						JOptionPane.WARNING_MESSAGE );
					return false;
				}
			}
			return true;
		}

		private static boolean checkOverwrite( JFileChooser chooser, File[] files ) {
			for( File file : files ) {
				if( file.exists() ) {
					String title = chooser.getDialogTitle();
					Locale l = chooser.getLocale();
					Object[] options = {
						UIManager.getString( "OptionPane.yesButtonText", l ),
						UIManager.getString( "OptionPane.noButtonText", l ),				};
					int result = JOptionPane.showOptionDialog( chooser,
						file.getName() + " already exists.\nDo you want to replace it?",
						"Confirm " + (title != null ? title : "Save"),
						JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE,
						null, options, options[1] );
					return (result == 0);
				}
			}
			return true;
		}

		//---- class SwingApproveContext ----

		private static class SwingApproveContext
			extends ApproveContext
		{
			private final JFileChooser chooser;

			SwingApproveContext( JFileChooser chooser ) {
				this.chooser = chooser;
			}

			@Override
			public int showMessageDialog( int messageType, String primaryText,
				String secondaryText, int defaultButton, String... buttons )
			{
				// title
				String title = chooser.getDialogTitle();
				if( title == null ) {
					Window window = SwingUtilities.windowForComponent( chooser );
					if( window instanceof JDialog )
						title = ((JDialog)window).getTitle();
				}

				// concat primary and secondary texts
				if( secondaryText != null )
					primaryText = primaryText + "\n\n" + secondaryText;

				// remove button mnemonics ("__" -> "_", "_" -> "")
				for( int i = 0; i < buttons.length; i++ )
					buttons[i] = buttons[i].replace( "__", "\u0001" ).replace( "_", "" ).replace( "\u0001", "_" );

				// use "OK" button if no buttons given
				if( buttons.length == 0 )
					buttons = new String[] { UIManager.getString( "OptionPane.okButtonText", Locale.getDefault() ) };

				return JOptionPane.showOptionDialog( chooser,
					primaryText, title, JOptionPane.YES_NO_OPTION, messageType,
					null, buttons, buttons[Math.min( Math.max( defaultButton, 0 ), buttons.length - 1 )] );
			}
		}

		//---- class SwingGlobFilter ------------------------------------------

		private static class SwingGlobFilter
			extends javax.swing.filechooser.FileFilter
		{
			private final String description;
			private final String[] patterns;
			private Pattern regexPattern;

			SwingGlobFilter( String description, String... patterns ) {
				this.description = description;
				this.patterns = patterns;
			}

			@Override
			public String getDescription() {
				return description;
			}

			@Override
			public boolean accept( File f ) {
				if( f == null )
					return false;

				if( f.isDirectory() )
					return true;

				initRegexPattern();
				return regexPattern.matcher( f.getName() ).matches();
			}

			private void initRegexPattern() {
				if( regexPattern != null )
					return;

				StringBuilder buf = new StringBuilder();
				for( String pattern : patterns ) {
					if( buf.length() > 0 )
						buf.append( '|' );
					glob2regexPattern( pattern, buf );
				}
				regexPattern = Pattern.compile( buf.toString(), Pattern.CASE_INSENSITIVE );
			}

			private static void glob2regexPattern( String globPattern, StringBuilder buf ) {
				int globLength = globPattern.length();

				// on windows, a pattern ending with "*.*" is equal to ending with "*"
				if( SystemInfo.isWindows && globPattern.endsWith( "*.*" ) )
					globLength -= 2;

				for( int i = 0; i < globLength; i++ ) {
					char ch = globPattern.charAt( i );
					switch( ch ) {
						// glob pattern
						case '*': buf.append( ".*" ); break;
						case '?': buf.append( '.' ); break;

						// escape special regex characters
						case '\\':
						case '.':
						case '+':
						case '^':
						case '$':
						case '(':
						case ')':
						case '{':
						case '}':
						case '[':
						case ']':
						case '|':
							buf.append( '\\' ).append( ch );
							break;

						default: buf.append( ch ); break;
					}
				}
			}
		}
	}

	//---- class FileFilter ---------------------------------------------------

	/** @see javax.swing.filechooser.FileFilter */
	public static abstract class FileFilter {
		/** @see javax.swing.filechooser.FileFilter#getDescription() */
		public abstract String getDescription();
	}

	//---- class FileNameExtensionFilter --------------------------------------

	/** @see javax.swing.filechooser.FileNameExtensionFilter */
	public static final class FileNameExtensionFilter
		extends FileFilter
	{
		private final String description;
		private final String[] extensions;

		/** @see javax.swing.filechooser.FileNameExtensionFilter#FileNameExtensionFilter(String, String...) */
		public FileNameExtensionFilter( String description, String... extensions ) {
			if( extensions == null || extensions.length == 0 )
				throw new IllegalArgumentException( "Missing extensions" );
			for( String extension : extensions ) {
				if( extension == null || extension.isEmpty() )
					throw new IllegalArgumentException( "Extension is null or empty string" );
				if( extension.indexOf( '.' ) >= 0 || extension.indexOf( '*' ) >= 0 )
					throw new IllegalArgumentException( "Extension must not contain '.' or '*'" );
			}

			this.description = description;
			this.extensions = extensions.clone();
		}

		/** @see javax.swing.filechooser.FileNameExtensionFilter#getDescription() */
		@Override
		public String getDescription() {
			return description;
		}

		/** @see javax.swing.filechooser.FileNameExtensionFilter#getExtensions() */
		public String[] getExtensions() {
			return extensions.clone();
		}

		@Override
		public String toString() {
			return super.toString() + "[description=" + description + " extensions=" + Arrays.toString( extensions ) + "]";
		}
	}

	//---- class PatternFilter ------------------------------------------------

	/**
	 * A case-insensitive file filter which accepts file patterns containing
	 * the wildcard characters {@code *?} on Windows and Linux.
	 * <ul>
	 *   <li>{@code '*'} matches any sequence of characters.
	 *   <li>{@code '?'} matches any single character.
	 * </ul>
	 * Sample filters: {@code *.tar.gz} or {@code *_copy.txt}
	 * <p>
	 * <b>Warning</b>: This filter is <b>not supported on macOS</b>.
	 * If used on macOS, the Swing file chooser {@link JFileChooser} is shown
	 * (instead of macOS file dialog) and a warning is logged.
	 * To avoid this, do not use this filter on macOS.
	 * <p>
	 * E.g.:
	 * <pre>{@code
	 * if( SystemInfo.isMacOS )
	 *     chooser.addChoosableFileFilter( new FileNameExtensionFilter( "Compressed TAR", "tgz" ) );
	 * else
	 *     chooser.addChoosableFileFilter( new PatternFilter( "Compressed TAR", "*.tar.gz" ) );
	 * } );
	 * }</pre>
	 *
	 * @see FileNameExtensionFilter
	 * @since 3.7.1
	 */
	public static final class PatternFilter
		extends FileFilter
	{
		private final String description;
		private final String[] patterns;

		public PatternFilter( String description, String... patterns ) {
			if( patterns == null || patterns.length == 0 )
				throw new IllegalArgumentException( "Missing patterns" );
			for( String extension : patterns ) {
				if( extension == null || extension.isEmpty() )
					throw new IllegalArgumentException( "Pattern is null or empty string" );
			}

			this.description = description;
			this.patterns = patterns.clone();
		}

		@Override
		public String getDescription() {
			return description;
		}

		public String[] getPatterns() {
			return patterns.clone();
		}

		@Override
		public String toString() {
			return super.toString() + "[description=" + description + " patterns=" + Arrays.toString( patterns ) + "]";
		}
	}

	//---- class AcceptAllFileFilter ------------------------------------------

	private static final class AcceptAllFileFilter
		extends FileFilter
	{
		@Override
		public String getDescription() {
			return UIManager.getString( "FileChooser.acceptAllFileFilterText" );
		}
	}

	//---- class ApproveCallback ----------------------------------------------

	public interface ApproveCallback {
		/**
		 * @param selectedFiles one or more selected files
		 * @param context context object that provides additional methods
		 * @return If the callback returns {@link #CANCEL_OPTION}, then the file dialog stays open.
		 *         If it returns {@link #APPROVE_OPTION} (or any other value other than {@link #CANCEL_OPTION}),
		 *         the file dialog is closed and the {@code show...Dialog()} methods return that value.
		 */
		int approve( File[] selectedFiles, ApproveContext context );
	}

	//---- class ApproveContext -----------------------------------------------

	public static abstract class ApproveContext {
		/**
		 * Shows a modal (operating system) message dialog as child of the system file dialog.
		 * <p>
		 * Use this instead of {@link JOptionPane} in approve callbacks.
		 *
		 * @param messageType type of message being displayed:
		 *        {@link JOptionPane#ERROR_MESSAGE}, {@link JOptionPane#INFORMATION_MESSAGE},
		 *        {@link JOptionPane#WARNING_MESSAGE}, {@link JOptionPane#QUESTION_MESSAGE} or
		 *        {@link JOptionPane#PLAIN_MESSAGE}
		 * @param primaryText primary text
		 * @param secondaryText secondary text; shown below of primary text; or {@code null}
		 * @param defaultButton index of the default button, which can be pressed using ENTER key
		 * @param buttons texts of the buttons; if no buttons given the a default "OK" button is shown.
		 *        Use '_' for mnemonics (e.g. "_Choose")
		 *        Use '__' for '_' character (e.g. "Choose__and__Quit").
		 * @return index of pressed button; or -1 for ESC key
		 */
		public abstract int showMessageDialog( int messageType, String primaryText,
			String secondaryText, int defaultButton, String... buttons );
	}

	//---- class StateStore ---------------------------------------------------

	/**
	 * Simple state storage used to persist file chooser state (e.g. last used directory).
	 *
	 * @see SystemFileChooser#setStateStore(StateStore)
	 * @see SystemFileChooser#setStateStoreID(String)
	 */
	public interface StateStore {
		String KEY_CURRENT_DIRECTORY = "currentDirectory";

		/**
		 * Returns the value for the given key, or the default value if there is no value stored.
		 */
		String get( String key, String def );

		/**
		 * Stores the given key and value. If value is {@code null}, it is removed from the store.
		 */
		void put( String key, String value );
	}
}
