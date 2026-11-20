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

#include <jawt.h>
#include <linux/jawt_md.h>
#include <gtk/gtk.h>
#include <gdk/gdkx.h>
#include <glib/gi18n.h>
#include "JNIUtils.h"
#include "com_formdev_flatlaf_ui_FlatNativeLinuxLibrary.h"

/**
 * @author Karl Tauber
 * @since 3.7
 */

// declare external methods
extern Window getWindowHandle( JNIEnv* env, JAWT* awt, jobject window, Display** display_return );

// declare internal methods
static jobjectArray fileListToStringArray( JNIEnv* env, GSList* fileList );

// fields
static int settingsSchemaInstalled = -1;

#define FILTER_EXT_KEY "flatlaf-filter-ext"
#define FILTER_INDEX_KEY "flatlaf-filter-index"
#define PREV_FILTER_KEY "flatlaf-prev-filter"

//---- helper -----------------------------------------------------------------

#define isOptionSet( option ) ((optionsSet & com_formdev_flatlaf_ui_FlatNativeLinuxLibrary_ ## option) != 0)
#define isOptionClear( option ) ((optionsClear & com_formdev_flatlaf_ui_FlatNativeLinuxLibrary_ ## option) != 0)
#define isOptionSetOrClear( option ) (isOptionSet( option ) || isOptionClear( option ))

static jobjectArray newJavaStringArray( JNIEnv* env, jsize count ) {
	jclass stringClass = env->FindClass( "java/lang/String" );
	jobjectArray array = env->NewObjectArray( count, stringClass, NULL );
	env->DeleteLocalRef( stringClass );
	return array;
}

/**
 * Derives the extension from a filter pattern.
 * E.g. "*.txt" --> "txt".
 * Returns NULL if pattern does not have the form "*.ext"
 * (or if extension contains wildcard characters).
 * The returned string must be freed with g_free().
 */
static gchar* extensionFromPattern( const char* pattern ) {
	if( pattern[0] != '*' || pattern[1] != '.' )
		return NULL;

	const char* ext = pattern + 2;
	if( *ext == 0 || strpbrk( ext, "*?/" ) != NULL )
		return NULL;

	return g_strdup( ext );
}

/**
 * Converts a pattern, which may contain wildcard characters '*' and '?',
 * into a case-insensitive GTK glob pattern.
 * E.g. "*.txt" --> "*.[tT][xX][tT]".
 * Glob special characters '[', ']' and '\' are escaped, so that they match literally
 * (bracket expressions like "[a-z]" are not supported).
 * Pattern must be UTF-8 encoded.
 * The returned string must be freed with g_free().
 */
static gchar* caseInsensitiveGlobPattern( const char* pattern ) {
	GString* buf = g_string_new( NULL );
	for( const char* p = pattern; *p != 0; p = g_utf8_next_char( p ) ) {
		gunichar c = g_utf8_get_char( p );
		if( c == '[' || c == ']' || c == '\\' ) {
			// escape (GTK 3 supports backslash escaping on Linux)
			g_string_append_c( buf, '\\' );
			g_string_append_c( buf, static_cast<gchar>( c ) );
			continue;
		}

		gunichar lower = g_unichar_tolower( c );
		gunichar upper = g_unichar_toupper( c );
		if( g_unichar_isalpha( c ) && lower != upper ) {
			// letter --> case-insensitive bracket expression (e.g. "[tT]")
			g_string_append_c( buf, '[' );
			g_string_append_unichar( buf, lower );
			g_string_append_unichar( buf, upper );
			g_string_append_c( buf, ']' );
		} else
			g_string_append_unichar( buf, c );
	}
	return g_string_free( buf, FALSE );
}

static void initFilters( GtkFileChooser* chooser, JNIEnv* env, jint fileTypeIndex, jobjectArray fileTypes ) {
	jint length = env->GetArrayLength( fileTypes );
	if( length <= 0 )
		return;

	GtkFileFilter* filter = NULL;
	int filterIndex = 0;
	bool firstPattern = false;
	for( int i = 0; i < length; i++ ) {
		jstring jstr = (jstring) env->GetObjectArrayElement( fileTypes, i );
		if( jstr == NULL ) {
			if( filter != NULL ) {
				gtk_file_chooser_add_filter( chooser, filter );
				if( fileTypeIndex == filterIndex )
					gtk_file_chooser_set_filter( chooser, filter );
				g_object_set_data( G_OBJECT( filter ), FILTER_INDEX_KEY, GINT_TO_POINTER( filterIndex + 1 ) );
				filter = NULL;
				filterIndex++;
			}
			continue;
		}

		AutoReleaseStringUTF8 str( env, jstr, true );
		if( filter == NULL ) {
			filter = gtk_file_filter_new();
			gtk_file_filter_set_name( filter, str );
			firstPattern = true;
		} else {
			// GTK 3 patterns are case-sensitive --> make them case-insensitive
			gchar* pattern = caseInsensitiveGlobPattern( str );
			gtk_file_filter_add_pattern( filter, pattern );
			g_free( pattern );

			// remember extension of first pattern (used to append extension in save dialog)
			if( firstPattern ) {
				firstPattern = false;
				gchar* ext = extensionFromPattern( str );
				if( ext != NULL )
					g_object_set_data_full( G_OBJECT( filter ), FILTER_EXT_KEY, ext, g_free );
			}
		}
	}
}

static GdkWindow* getGdkWindow( JNIEnv* env, jobject window ) {
	// get the AWT
	JAWT awt;
	awt.version = JAWT_VERSION_1_4;
	if( !JAWT_GetAWT( env, &awt ) )
		return NULL;

	// get Xlib window and display from AWT window
	Display* display;
	Window w = getWindowHandle( env, &awt, window, &display );
	if( w == 0 )
		return NULL;

	// based on GetAllocNativeWindowHandle() from https://github.com/btzy/nativefiledialog-extended
	// https://github.com/btzy/nativefiledialog-extended/blob/29e3bcb578345b9fa345d1d7683f00c150565ca3/src/nfd_gtk.cpp#L384-L437
	GdkDisplay* gdkDisplay = gdk_x11_lookup_xdisplay( display );
	if( gdkDisplay == NULL ) {
		// search for existing X11 display (there should only be one, even if multiple screens are connected)
		GdkDisplayManager* displayManager = gdk_display_manager_get();
		GSList* displays = gdk_display_manager_list_displays( displayManager );
		for( GSList* l = displays; l; l = l->next ) {
			if( GDK_IS_X11_DISPLAY( l->data ) ) {
				gdkDisplay = GDK_DISPLAY( l->data );
				break;
			}
		}
		g_slist_free( displays );

		// create our own X11 display
		if( gdkDisplay == NULL ) {
			gdk_set_allowed_backends( "x11" );
			gdkDisplay = gdk_display_manager_open_display( displayManager, NULL );
			gdk_set_allowed_backends( NULL );

			if( gdkDisplay == NULL )
				return NULL;
		}
	}

	return gdk_x11_window_foreign_new_for_display( gdkDisplay, w );
}

static void handle_realize( GtkWidget* dialog, gpointer data ) {
	GdkWindow* gdkOwner = static_cast<GdkWindow*>( data );

	// make file dialog a transient of owner window,
	// which centers file dialog on owner and keeps file dialog above owner
	gdk_window_set_transient_for( gtk_widget_get_window( dialog ), gdkOwner );

	// necessary because gdk_x11_window_foreign_new_for_display() increases the reference counter
	g_object_unref( gdkOwner );
}

struct ResponseData {
	JNIEnv* env;
	jobject callback;
	GSList* fileList;
	int filterIndex;
	bool appendExtension;
	bool overwriteConfirmation;

	ResponseData( JNIEnv* _env, jobject _callback, bool _appendExtension, bool _overwriteConfirmation ) {
		env = _env;
		callback = _callback;
		fileList = NULL;
		filterIndex = -1;
		appendExtension = _appendExtension;
		overwriteConfirmation = _overwriteConfirmation;
	}
};

/**
 * Appends the extension of the selected filter to the file name,
 * if the file name does not match the selected filter.
 * Also updates the name field in the file dialog.
 * Returns the new file path, or NULL if the file name was not changed.
 * The returned string must be freed with g_free().
 */
static gchar* appendFilterExtension( GtkFileChooser* chooser, const gchar* filename ) {
	GtkFileFilter* filter = gtk_file_chooser_get_filter( chooser );
	const char* ext = (filter != NULL)
		? static_cast<const char*>( g_object_get_data( G_OBJECT( filter ), FILTER_EXT_KEY ) )
		: NULL;
	if( ext == NULL )
		return NULL; // e.g. "All Files" filter

	// check whether file name matches filter (uses same glob matching as GTK file list)
	gchar* basename = g_path_get_basename( filename );
	GtkFileFilterInfo info = {};
	info.contains = GTK_FILE_FILTER_DISPLAY_NAME;
	info.display_name = basename;
	bool matches = gtk_file_filter_filter( filter, &info );
	g_free( basename );
	if( matches )
		return NULL;

	// new file path
	const char* dot = g_str_has_suffix( filename, "." ) ? "" : ".";
	gchar* newFilename = g_strconcat( filename, dot, ext, NULL );

	// update name field so that user sees new name
	// (e.g. if overwrite confirmation is canceled and the file dialog stays open)
	// (use name field text, which may contain a relative path, to keep current folder)
	gchar* currentName = gtk_file_chooser_get_current_name( chooser );
	if( currentName != NULL && *currentName != 0 ) {
		gchar* newName = g_strconcat( currentName, dot, ext, NULL );
		gtk_file_chooser_set_current_name( chooser, newName );
		g_free( newName );
	}
	g_free( currentName );

	return newFilename;
}

/**
 * Invoked when the user selects another filter in the save dialog.
 * Replaces the extension in the name field with the extension of the new filter
 * (like the Windows file dialog does), if the name matches the previous filter.
 * E.g. "foo.txt" --> "foo.md" when switching from "*.txt" to "*.md" filter.
 * Names that do not match the previous filter (e.g. "foo.bak") are not changed.
 */
static void handle_filter_changed( GObject* object, GParamSpec* pspec, gpointer data ) {
	GtkFileChooser* chooser = GTK_FILE_CHOOSER( object );
	GtkFileFilter* oldFilter = static_cast<GtkFileFilter*>( g_object_get_data( object, PREV_FILTER_KEY ) );
	GtkFileFilter* newFilter = gtk_file_chooser_get_filter( chooser );
	g_object_set_data( object, PREV_FILTER_KEY, newFilter );
	if( oldFilter == NULL || newFilter == NULL || oldFilter == newFilter )
		return;

	// both filters must have an extension (e.g. not "All Files")
	const char* oldExt = static_cast<const char*>( g_object_get_data( G_OBJECT( oldFilter ), FILTER_EXT_KEY ) );
	const char* newExt = static_cast<const char*>( g_object_get_data( G_OBJECT( newFilter ), FILTER_EXT_KEY ) );
	if( oldExt == NULL || newExt == NULL )
		return;

	// name field text, which may contain a relative path
	gchar* currentName = gtk_file_chooser_get_current_name( chooser );
	if( currentName == NULL || *currentName == 0 ) {
		g_free( currentName );
		return;
	}

	// find extension in last path segment (ignore leading dot, e.g. ".bashrc")
	const char* slash = strrchr( currentName, '/' );
	const char* name = (slash != NULL) ? slash + 1 : currentName;
	const char* dot = strrchr( name, '.' );

	// check whether name matches previous filter (uses same glob matching as GTK file list)
	bool matches = false;
	if( dot != NULL && dot != name ) {
		GtkFileFilterInfo info = {};
		info.contains = GTK_FILE_FILTER_DISPLAY_NAME;
		info.display_name = name;
		matches = gtk_file_filter_filter( oldFilter, &info );
	}

	if( matches ) {
		// if name ends with extension of previous filter, replace whole extension
		// (necessary for extensions containing dots; e.g. "foo.tar.gz" --> "foo.zip")
		size_t nameLength = strlen( name );
		size_t oldExtLength = strlen( oldExt );
		if( nameLength > oldExtLength + 1 &&
			name[nameLength - oldExtLength - 1] == '.' &&
			g_ascii_strcasecmp( name + nameLength - oldExtLength, oldExt ) == 0 )
			dot = name + nameLength - oldExtLength - 1;

		gchar* base = g_strndup( currentName, dot - currentName );
		gchar* newName = g_strconcat( base, ".", newExt, NULL );
		gtk_file_chooser_set_current_name( chooser, newName );
		g_free( newName );
		g_free( base );
	}

	g_free( currentName );
}

/**
 * Shows overwrite confirmation dialog.
 * Uses same texts as GTK 3 (and translations from GTK).
 * Returns true if user confirmed replacing the file.
 */
static bool confirmOverwrite( GtkWindow* parent, const gchar* filename ) {
	#define GTK_( text ) g_dgettext( "gtk30", text )

	gchar* fileDisplayName = g_filename_display_basename( filename );
	gchar* folder = g_path_get_dirname( filename );
	gchar* folderDisplayName = g_filename_display_basename( folder );

	// see confirm_dialog_should_accept_filename() in gtk/gtkfilechooserwidget.c
	GtkWidget* dialog = gtk_message_dialog_new( parent,
		static_cast<GtkDialogFlags>( GTK_DIALOG_MODAL | GTK_DIALOG_DESTROY_WITH_PARENT ),
		GTK_MESSAGE_QUESTION, GTK_BUTTONS_NONE,
		GTK_( "A file named “%s” already exists.  Do you want to replace it?" ), fileDisplayName );
	gtk_message_dialog_format_secondary_text( GTK_MESSAGE_DIALOG( dialog ),
		GTK_( "The file already exists in “%s”.  Replacing it will overwrite its contents." ), folderDisplayName );
	gtk_dialog_add_button( GTK_DIALOG( dialog ), GTK_( "_Cancel" ), GTK_RESPONSE_CANCEL );
	gtk_dialog_add_button( GTK_DIALOG( dialog ), GTK_( "_Replace" ), GTK_RESPONSE_ACCEPT );
	gtk_dialog_set_default_response( GTK_DIALOG( dialog ), GTK_RESPONSE_ACCEPT );

	if( gtk_window_has_group( parent ) )
		gtk_window_group_add_window( gtk_window_get_group( parent ), GTK_WINDOW( dialog ) );

	gint responseId = gtk_dialog_run( GTK_DIALOG( dialog ) );
	gtk_widget_destroy( dialog );

	g_free( folderDisplayName );
	g_free( folder );
	g_free( fileDisplayName );

	#undef GTK_
	return responseId == GTK_RESPONSE_ACCEPT;
}

/**
 * Returns selected files.
 * If saveFilename is not NULL (save dialog), returns it instead of the file from the dialog.
 */
static GSList* getFilenames( GtkFileChooser* chooser, const gchar* saveFilename ) {
	return (saveFilename != NULL)
		? g_slist_prepend( NULL, g_strdup( saveFilename ) )
		: gtk_file_chooser_get_filenames( chooser );
}

static void handle_response( GtkWidget* dialog, gint responseId, gpointer data ) {
	GtkFileChooser* chooser = GTK_FILE_CHOOSER( dialog );
	ResponseData *response = static_cast<ResponseData*>( data );

	// in save dialog, append extension of selected filter to file name (like macOS does)
	// and do overwrite confirmation for the final file name
	// (GTK overwrite confirmation is disabled in this case)
	gchar* saveFilename = NULL;
	if( responseId == GTK_RESPONSE_ACCEPT &&
		(response->appendExtension || response->overwriteConfirmation) &&
		gtk_file_chooser_get_action( chooser ) == GTK_FILE_CHOOSER_ACTION_SAVE )
	{
		saveFilename = gtk_file_chooser_get_filename( chooser );
		if( saveFilename != NULL ) {
			if( response->appendExtension ) {
				gchar* newFilename = appendFilterExtension( chooser, saveFilename );
				if( newFilename != NULL ) {
					g_free( saveFilename );
					saveFilename = newFilename;

					// if a folder with the new name exists, change into it (as GTK does)
					if( g_file_test( saveFilename, G_FILE_TEST_IS_DIR ) ) {
						gtk_file_chooser_set_current_folder( chooser, saveFilename );
						gtk_file_chooser_set_current_name( chooser, "" );
						g_free( saveFilename );
						return; // keep dialog open
					}
				}
			}

			if( response->overwriteConfirmation &&
				g_file_test( saveFilename, G_FILE_TEST_EXISTS ) &&
				!confirmOverwrite( GTK_WINDOW( dialog ), saveFilename ) )
			{
				g_free( saveFilename );
				return; // keep dialog open
			}
		}
	}

	// get selected filter (even if user cancels dialog)
	GtkFileFilter* filter = gtk_file_chooser_get_filter( chooser );
	response->filterIndex = (filter != NULL)
		? GPOINTER_TO_INT( g_object_get_data( G_OBJECT( filter ), FILTER_INDEX_KEY ) ) - 1
		: -1;

	// get filenames if user pressed OK
	if( responseId == GTK_RESPONSE_ACCEPT ) {
		if( response->callback != NULL ) {
			GSList* fileList = getFilenames( chooser, saveFilename );
			jobjectArray files = fileListToStringArray( response->env, fileList );
			jint filterIndex = response->filterIndex;
			GtkWindow* window = GTK_WINDOW( dialog );

			// invoke callback: boolean approve( String[] files, long hwnd );
			jclass cls = response->env->GetObjectClass( response->callback );
			jmethodID approveID = response->env->GetMethodID( cls, "approve", "([Ljava/lang/String;IJ)Z" );
			bool approved = true;
			if( approveID != NULL ) {
				approved = response->env->CallBooleanMethod( response->callback, approveID, files, filterIndex, window );
				if( response->env->ExceptionCheck() )
					approved = false; // callback threw an exception --> keep dialog open
			}
			if( response->env->ExceptionCheck() ) {
				// print stack trace and clear exception because further JNI calls
				// are not allowed while an exception is pending
				response->env->ExceptionDescribe();
				response->env->ExceptionClear();
			}
			response->env->DeleteLocalRef( files );
			response->env->DeleteLocalRef( cls );
			if( !approved ) {
				g_free( saveFilename );
				return; // keep dialog open
			}
		}

		response->fileList = getFilenames( chooser, saveFilename );
	}
	g_free( saveFilename );

	// hide/destroy file dialog and quit loop
	gtk_widget_hide( dialog );
	gtk_widget_destroy( dialog );
	gtk_main_quit();
}

//---- JNI methods ------------------------------------------------------------

extern "C"
JNIEXPORT jobjectArray JNICALL Java_com_formdev_flatlaf_ui_FlatNativeLinuxLibrary_showFileChooser
	( JNIEnv* env, jclass cls, jobject owner, jint dark, jboolean open,
		jstring title, jstring okButtonLabel, jstring currentName, jstring currentFolder,
		jint optionsSet, jint optionsClear, jobject callback,
		jint fileTypeIndex, jobjectArray fileTypes, jintArray retFileTypeIndex )
{
	// initialize GTK
	if( !gtk_init_check( NULL, NULL ) )
		return NULL;

	// check whether required GSettings schemas are installed (e.g. on NixOS)
	// this avoids output of following message on console, followed by an application crash:
	//   GLib-GIO-ERROR: No GSettings schemas are installed on the system
	if( settingsSchemaInstalled < 0 ) {
		GSettingsSchemaSource* schemaSource = g_settings_schema_source_get_default();
		GSettingsSchema* schema = (schemaSource != NULL)
			? g_settings_schema_source_lookup( schemaSource, "org.gtk.Settings.FileChooser", FALSE )
			: NULL;
		if( schema != NULL )
			g_settings_schema_unref( schema );

		settingsSchemaInstalled = (schema != NULL);
	}
	if( settingsSchemaInstalled <= 0 )
		return NULL;

	// convert Java strings to C strings
	AutoReleaseStringUTF8 ctitle( env, title );
	AutoReleaseStringUTF8 cokButtonLabel( env, okButtonLabel );
	AutoReleaseStringUTF8 ccurrentName( env, currentName );
	AutoReleaseStringUTF8 ccurrentFolder( env, currentFolder );

	// create GTK file chooser dialog
	// https://docs.gtk.org/gtk3/class.FileChooserDialog.html
	bool selectFolder = isOptionSet( FC_select_folder );
	bool multiSelect = isOptionSet( FC_select_multiple );
	GtkWidget* dialog = gtk_file_chooser_dialog_new(
		(ctitle != NULL) ? ctitle
			: (selectFolder ? (multiSelect ? _("Select Folders") : _("Select Folder"))
				: (open ? ((multiSelect ? _("Open Files") : _("Open File"))) : _("Save File"))),
		NULL, // can not use AWT X11 window as parent because GtkWindow is required
		selectFolder ? GTK_FILE_CHOOSER_ACTION_SELECT_FOLDER
			: (open ? GTK_FILE_CHOOSER_ACTION_OPEN : GTK_FILE_CHOOSER_ACTION_SAVE),
		_("_Cancel"), GTK_RESPONSE_CANCEL,
		(cokButtonLabel != NULL) ? cokButtonLabel
			: (selectFolder ? _("_Select") : (open ? _("_Open") : _("_Save"))), GTK_RESPONSE_ACCEPT,
		NULL ); // marks end of buttons
	GtkFileChooser* chooser = GTK_FILE_CHOOSER( dialog );

	// set current name and folder
	if( !open && ccurrentName != NULL )
		gtk_file_chooser_set_current_name( chooser, ccurrentName );
	if( ccurrentFolder != NULL )
		gtk_file_chooser_set_current_folder( chooser, ccurrentFolder );

	// set options
	if( isOptionSetOrClear( FC_select_multiple ) )
		gtk_file_chooser_set_select_multiple( chooser, isOptionSet( FC_select_multiple ) );
	if( isOptionSetOrClear( FC_show_hidden ) )
		gtk_file_chooser_set_show_hidden( chooser, isOptionSet( FC_show_hidden ) );
	if( isOptionSetOrClear( FC_local_only ) )
		gtk_file_chooser_set_local_only( chooser, isOptionSet( FC_local_only ) );
	// if extension is appended in save dialog, do overwrite confirmation ourself
	// (after appending extension), because GTK would ask for the file name without extension
	bool appendExtension = !open && !selectFolder && isOptionSet( FC_append_extension );
	bool ownOverwriteConfirmation = appendExtension && isOptionSet( FC_do_overwrite_confirmation );
	if( ownOverwriteConfirmation )
		gtk_file_chooser_set_do_overwrite_confirmation( chooser, false );
	else if( isOptionSetOrClear( FC_do_overwrite_confirmation ) )
		gtk_file_chooser_set_do_overwrite_confirmation( chooser, isOptionSet( FC_do_overwrite_confirmation ) );
	if( isOptionSetOrClear( FC_create_folders ) )
		gtk_file_chooser_set_create_folders( chooser, isOptionSet( FC_create_folders ) );

	// initialize filter
	initFilters( chooser, env, fileTypeIndex, fileTypes );

	// in save dialog, replace extension in name field when user selects another filter
	// (connect after initFilters() to ignore initial filter selection)
	if( appendExtension ) {
		g_object_set_data( G_OBJECT( chooser ), PREV_FILTER_KEY, gtk_file_chooser_get_filter( chooser ) );
		g_signal_connect( dialog, "notify::filter", G_CALLBACK( handle_filter_changed ), NULL );
	}

	// setup modality
	GdkWindow* gdkOwner = (owner != NULL) ? getGdkWindow( env, owner ) : NULL;
	if( gdkOwner != NULL ) {
		gtk_window_set_modal( GTK_WINDOW( dialog ), true );

		// file dialog should use same screen as owner
		GdkScreen* screen = gdk_window_get_screen( gdkOwner );
		gtk_window_set_screen( GTK_WINDOW( dialog ), screen );

		// set the transient when the file dialog is realized
		g_signal_connect( dialog, "realize", G_CALLBACK( handle_realize ), gdkOwner );

		// set light/dark appearance
		if( dark >= 0 ) {
			GtkSettings *settings = gtk_settings_get_for_screen( screen );

			// get current GTK theme
			gchar* currentGtkTheme = NULL;
			g_object_get( settings, "gtk-theme-name", &currentGtkTheme, NULL );

			const char* darkSuffix = "-dark";
			bool isDarkGtkTheme = (currentGtkTheme != NULL && g_str_has_suffix( currentGtkTheme, darkSuffix ));
			if( isDarkGtkTheme && dark == 0 ) {
				// current GTK theme is dark, but FlatLaf theme is light
				// in this case, "gtk-application-prefer-dark-theme" does not work
				// and there is no "gtk-application-prefer-light-theme" setting
				// --> try to switch to light GTK theme (if available)
				gchar* lightGtkTheme = g_strndup( currentGtkTheme, strlen( currentGtkTheme ) - strlen( darkSuffix ) );
				gchar* themeDir = g_strdup_printf( "/usr/share/themes/%s", lightGtkTheme );
				if( g_file_test( themeDir, G_FILE_TEST_IS_DIR ) )
					g_object_set( settings, "gtk-theme-name", lightGtkTheme, NULL );
				g_free( themeDir );
				g_free( lightGtkTheme );
			}

			g_free( currentGtkTheme );

			// let GTK know whether we prefer a dark theme
			g_object_set( settings, "gtk-application-prefer-dark-theme", (dark == 1), NULL );
		}
	}

	// show dialog
	// (similar to what's done in sun_awt_X11_GtkFileDialogPeer.c)
	ResponseData responseData( env, callback, appendExtension, ownOverwriteConfirmation );
	g_signal_connect( dialog, "response", G_CALLBACK( handle_response ), &responseData );
	gtk_widget_show( dialog );

	// necessary to bring file dialog to the front (and make it active)
	// see issues:
	//     https://github.com/btzy/nativefiledialog-extended/issues/31
	//     https://github.com/mlabbe/nativefiledialog/pull/92
	//     https://github.com/guillaumechereau/noc/pull/11
	if( GDK_IS_X11_DISPLAY( gtk_widget_get_display( GTK_WIDGET( dialog ) ) ) ) {
		GdkWindow* gdkWindow = gtk_widget_get_window( GTK_WIDGET( dialog ) );
		gdk_window_set_events( gdkWindow, static_cast<GdkEventMask>( gdk_window_get_events( gdkWindow ) | GDK_PROPERTY_CHANGE_MASK ) );
		gtk_window_present_with_time( GTK_WINDOW( dialog ), gdk_x11_get_server_time( gdkWindow ) );
	}

	// necessary because gtk_main() internally invokes gdk_threads_leave() followed by gdk_threads_enter()
	// see https://github.com/GNOME/gtk/blob/gtk-3-24-50/gtk/gtkmain.c#L1331-L1333
	gdk_threads_enter();

	// start event loop (will be quit in response handler)
	gtk_main();

	// without this, GDK threads would be locked after gtk_main() and cause deadlock
	// in java.awt.Desktop methods  
	gdk_threads_leave();

	// return selected filter
	jint selectedFilterIndex = responseData.filterIndex;
	env->SetIntArrayRegion( retFileTypeIndex, 0, 1, &selectedFilterIndex );

	// return empty array if canceled
	if( responseData.fileList == NULL )
		return newJavaStringArray( env, 0 );

	// convert GSList to Java string array
	return fileListToStringArray( env, responseData.fileList );
}

static jobjectArray fileListToStringArray( JNIEnv* env, GSList* fileList ) {
	guint count = g_slist_length( fileList );
	jobjectArray array = newJavaStringArray( env, count );
	GSList* it = fileList;
	for( int i = 0; i < count; i++, it = it->next ) {
		gchar* path = (gchar*) it->data;

		// convert from GLib file name encoding (usually UTF-8) to UTF-8
		// (if file name is not valid in that encoding, use display name,
		// where invalid bytes are replaced with U+FFFD)
		gchar* utf8Path = g_filename_to_utf8( path, -1, NULL, NULL, NULL );
		if( utf8Path == NULL )
			utf8Path = g_filename_display_name( path );
		jstring jpath = newJavaStringUTF8( env, utf8Path );
		g_free( utf8Path );
		g_free( path );

		env->SetObjectArrayElement( array, i, jpath );
		env->DeleteLocalRef( jpath );
	}
	g_slist_free( fileList );
	return array;
}
