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

#include <string.h>
#include <gtk/gtk.h>

/**
 * @author Karl Tauber
 * @since 3.8.1
 */

// declare exported methods
void setGtkThemeAppearance( GdkScreen* screen, int dark );

//---- helper -----------------------------------------------------------------

static bool hasGtk3Theme( const gchar* themesDir, const gchar* themeName ) {
	gchar* dir = g_build_filename( themesDir, themeName, "gtk-3.0", NULL );
	bool exists = g_file_test( dir, G_FILE_TEST_IS_DIR );
	g_free( dir );
	return exists;
}

/**
 * Checks whether a GTK 3 theme with the given name is available.
 * Searches built-in themes and the same folders as GTK 3
 * (see gtk_css_provider_get_named() in gtk/gtkcssprovider.c).
 */
static bool isGtkThemeAvailable( const gchar* themeName ) {
	// themes built into GTK 3 (as resources; usually not in /usr/share/themes)
	if( strcmp( themeName, "Adwaita" ) == 0 ||
		strcmp( themeName, "HighContrast" ) == 0 ||
		strcmp( themeName, "HighContrastInverse" ) == 0 )
	  return true;

	// $XDG_DATA_HOME/themes (usually ~/.local/share/themes)
	gchar* userThemesDir = g_build_filename( g_get_user_data_dir(), "themes", NULL );
	bool found = hasGtk3Theme( userThemesDir, themeName );
	g_free( userThemesDir );
	if( found )
		return true;

	// ~/.themes
	gchar* homeThemesDir = g_build_filename( g_get_home_dir(), ".themes", NULL );
	found = hasGtk3Theme( homeThemesDir, themeName );
	g_free( homeThemesDir );
	if( found )
		return true;

	// $XDG_DATA_DIRS/themes (usually /usr/local/share/themes and /usr/share/themes)
	for( const gchar* const* dataDirs = g_get_system_data_dirs(); *dataDirs != NULL; dataDirs++ ) {
		gchar* systemThemesDir = g_build_filename( *dataDirs, "themes", NULL );
		found = hasGtk3Theme( systemThemesDir, themeName );
		g_free( systemThemesDir );
		if( found )
			return true;
	}

	// GTK data prefix (in case it is not in $XDG_DATA_DIRS)
	return hasGtk3Theme( "/usr/share/themes", themeName );
}

//---- exported methods -------------------------------------------------------

/**
 * Sets light/dark appearance of GTK windows on the given screen.
 * dark: 1 = dark, 0 = light, -1 = do not change
 */
void setGtkThemeAppearance( GdkScreen* screen, int dark ) {
	if( dark < 0 )
		return;

	// not if environment variable GTK_THEME is set, because then GTK uses only that theme
	// and ignores "gtk-theme-name" and "gtk-application-prefer-dark-theme"
	// (empty value is treated by GTK as not set)
	const gchar* envGtkTheme = g_getenv( "GTK_THEME" );
	if( envGtkTheme != NULL && *envGtkTheme != 0 )
		return;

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
		if( isGtkThemeAvailable( lightGtkTheme ) )
			g_object_set( settings, "gtk-theme-name", lightGtkTheme, NULL );
		g_free( lightGtkTheme );
	}

	g_free( currentGtkTheme );

	// let GTK know whether we prefer a dark theme
	g_object_set( settings, "gtk-application-prefer-dark-theme", (dark == 1), NULL );
}
