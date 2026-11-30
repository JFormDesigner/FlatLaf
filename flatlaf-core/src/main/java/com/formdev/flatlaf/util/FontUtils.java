/*
 * Copyright 2022 FormDev Software GmbH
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

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import javax.swing.plaf.UIResource;
import javax.swing.text.StyleContext;
import com.formdev.flatlaf.ui.FlatNativeMacLibrary;

/**
 * Utility methods for fonts.
 *
 * @author Karl Tauber
 * @since 3
 */
public class FontUtils
{
	private static Map<String, Runnable> loadersMap;

	/**
	 * Gets a composite font for the given family, style and size.
	 * A composite font that is able to display all Unicode characters.
	 * The font family is loaded if necessary via {@link #loadFontFamily(String)}.
	 * <p>
	 * To get fonts derived from returned fonts, it is recommended to use one of the
	 * {@link Font#deriveFont} methods instead of invoking this method.
	 */
	public static Font getCompositeFont( String family, int style, int size ) {
		// macOS: fonts registered in CoreText already support font fallback
		if( SystemInfo.isMacOS ) {
			MacFonts.verify();
			Font font = MacFonts.getAliasFont( family, style, size );
			if( font != null )
				return font;
		}

		loadFontFamily( family );

		// using StyleContext.getFont() here because it uses
		// sun.font.FontUtilities.getCompositeFontUIResource()
		// and creates a composite font that is able to display all Unicode characters
		Font font = StyleContext.getDefaultStyleContext().getFont( family, style, size );

		// always return non-UIResource font to avoid side effects when using font
		// because Swing uninstalls UIResource fonts when switching L&F
		// (StyleContext.getFont() may return a UIResource)
		if( font instanceof UIResource )
			font = font.deriveFont( font.getStyle() );

		return font;
	}

	/**
	 * Registers a font family for lazy loading via {@link #loadFontFamily(String)}.
	 * <p>
	 * The given runnable is invoked when the given font family should be loaded.
	 * The runnable should invoke {@link #installFont(URL)} to load and register font(s)
	 * for the family.
	 * A family may consist of up to four font files for the supported font styles:
	 * regular (plain), italic, bold and bold-italic.
	 */
	public static void registerFontFamilyLoader( String family, Runnable loader ) {
		if( loadersMap == null )
			loadersMap = new HashMap<>();
		loadersMap.put( family, loader );
	}

	/**
	 * Loads a font family previously registered via {@link #registerFontFamilyLoader(String, Runnable)}.
	 * If the family is already loaded or no loader is registered for that family, nothing happens.
	 */
	public static void loadFontFamily( String family ) {
		if( !hasLoaders() )
			return;

		Runnable loader = loadersMap.remove( family );
		if( loader != null )
			loader.run();

		if( loadersMap != null && loadersMap.isEmpty() )
			loadersMap = null;
	}

	/**
	 * Loads a font file from the given url and registers it in the graphics environment.
	 * Uses {@link Font#createFont(int, InputStream)} and {@link GraphicsEnvironment#registerFont(Font)}.
	 */
	public static boolean installFont( URL url ) {
		if( SystemInfo.isMacOS && MacFonts.install( url ) )
			return true;

		try( InputStream in = url.openStream() ) {
			Font font = Font.createFont( Font.TRUETYPE_FONT, in );
			return GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont( font );
		} catch( FontFormatException | IOException ex ) {
			LoggingFacade.INSTANCE.logSevere( "FlatLaf: Failed to install font " + url, ex );
			return false;
		}
	}

	/**
	 * Returns all font family names available in the graphics environment.
	 * This invokes {@link GraphicsEnvironment#getAvailableFontFamilyNames()} and
	 * appends families registered for lazy loading via {@link #registerFontFamilyLoader(String, Runnable)}
	 * to the result.
	 */
	public static String[] getAvailableFontFamilyNames() {
		if( SystemInfo.isMacOS )
			MacFonts.verify();

		String[] availableFontFamilyNames = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
		if( !hasLoaders() )
			return availableFontFamilyNames;

		// append families that are not yet loaded
		ArrayList<String> result = new ArrayList<>( availableFontFamilyNames.length + loadersMap.size() );
		for( String name : availableFontFamilyNames )
			result.add( name );
		for( String name : loadersMap.keySet() ) {
			if( !result.contains( name ) )
				result.add( name );
		}

		return result.toArray( new String[result.size()] );
	}

	/**
	 * Returns all fonts available in the graphics environment.
	 * This first loads all families registered for lazy loading via {@link #registerFontFamilyLoader(String, Runnable)}
	 * and then invokes {@link GraphicsEnvironment#getAllFonts()}.
	 */
	public static Font[] getAllFonts() {
		if( SystemInfo.isMacOS )
			MacFonts.verify();

		loadAllFontFamilies();

		return GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts();
	}

	private static void loadAllFontFamilies() {
		if( hasLoaders() ) {
			// load all registered families
			String[] families = loadersMap.keySet().toArray( new String[loadersMap.size()] );
			for( String family : families )
				loadFontFamily( family );
		}
	}

	private static boolean hasLoaders() {
		return loadersMap != null && !loadersMap.isEmpty();
	}

	//---- class MacFonts -----------------------------------------------------

	/**
	 * On macOS, fonts registered via {@link GraphicsEnvironment#registerFont(Font)}
	 * are Java fonts ({@code sun.font.TrueTypeFont}) that do not support font fallback
	 * (e.g. CJK characters are not displayed). See issue #1174.
	 * <p>
	 * Fonts registered in CoreText before the JDK enumerates available fonts
	 * (which the JDK does only once) are loaded by the JDK as native fonts
	 * ({@code sun.font.CFont}), which support CoreText font fallback.
	 * <p>
	 * So {@link #install(URL)} registers fonts only in CoreText.
	 * Whether the JDK sees the fonts is verified later in {@link #verify()}
	 * (verifying immediately would trigger JDK font enumeration and fonts installed
	 * afterwards would not be seen by the JDK).
	 * {@link #verify()} is invoked from {@link FontUtils#getCompositeFont(String, int, int)}
	 * (which FlatLaf uses for all fonts), immediately before the JDK enumerates fonts.
	 * It first registers lazy font families (see {@link FontUtils#registerFontFamilyLoader(String, Runnable)})
	 * in CoreText, so that also lazy loaded fonts support font fallback.
	 * <p>
	 * Registering fonts in CoreText is cheap. CoreText reads font files lazily
	 * and fonts are not parsed in Java.
	 */
	private static class MacFonts
	{
		/** Fonts registered in CoreText, but not yet verified whether the JDK sees them. */
		private static List<PendingFont> pendingFonts;
		/** True if pending fonts have been verified (JDK has enumerated fonts). */
		private static boolean verified;
		/** True while registering lazy font families in CoreText. */
		private static boolean installingLazy;
		/**
		 * Family names (as used by Java) that are not families in CoreText
		 * (e.g. "Inter SemiBold" is part of family "Inter" in CoreText)
		 * mapped to style (Font.PLAIN, ...) and PostScript names.
		 */
		private static Map<String, Map<Integer, String>> familyAliases;

		private static class PendingFont {
			final String psName;
			final String family;
			final String subfamily;
			final File file;
			final boolean lazy;

			PendingFont( String psName, String family, String subfamily, File file, boolean lazy ) {
				this.psName = psName;
				this.family = family;
				this.subfamily = subfamily;
				this.file = file;
				this.lazy = lazy;
			}
		}

		/**
		 * Registers the font in CoreText.
		 *
		 * @return {@code true} if font was registered in CoreText;
		 *         {@code false} if font should be registered in Java
		 */
		static synchronized boolean install( URL url ) {
			if( verified || !FlatNativeMacLibrary.isLoaded() )
				return false;

			// CoreText requires a font file
			File file = getFontFile( url );
			if( file == null )
				return false;

			String[] names = FlatNativeMacLibrary.registerFont( file.getAbsolutePath() );
			if( names == null || names.length < 3 )
				return false;

			if( pendingFonts == null )
				pendingFonts = new ArrayList<>();
			for( int i = 0; i + 2 < names.length; i += 3 )
				pendingFonts.add( new PendingFont( names[i], names[i + 1], names[i + 2], file, installingLazy ) );
			return true;
		}

		/**
		 * Checks whether the JDK sees the fonts registered in CoreText.
		 * If not (because the JDK already enumerated fonts before they were registered),
		 * the fonts are registered in the JDK ({@code sun.font.TrueTypeFont}; without font fallback).
		 */
		static synchronized void verify() {
			if( verified )
				return;

			// register lazy font families in CoreText (before JDK enumerates fonts)
			if( hasLoaders() && FlatNativeMacLibrary.isLoaded() ) {
				installingLazy = true;
				try {
					loadAllFontFamilies();
				} finally {
					installingLazy = false;
				}
			}

			verified = true;

			if( pendingFonts == null )
				return;

			// family --> files (for lazy registration in JDK)
			Map<String, List<File>> lazyJavaFamilies = new LinkedHashMap<>();

			for( PendingFont pf : pendingFonts ) {
				// this triggers JDK font enumeration (only once)
				Font font = new Font( pf.psName, Font.PLAIN, 1 );

				boolean seenByJDK = pf.psName.equals( font.getPSName() );
				if( seenByJDK ) {
					// Java uses the "legacy" family name (e.g. "Inter SemiBold"),
					// but CoreText uses the typographic family name (e.g. "Inter")
					if( pf.family.equals( font.getFamily() ) )
						continue;

					// remember alias so that getCompositeFont() can return a font with font fallback
					if( familyAliases == null )
						familyAliases = new HashMap<>();
					familyAliases.computeIfAbsent( pf.family, k -> new HashMap<>() )
						.put( styleFromSubfamily( pf.subfamily ), pf.psName );

					// also register in JDK (below) so that "new Font( family, ... )" still works
					// (without font fallback)
				} else {
					// font was registered in CoreText too late
					LoggingFacade.INSTANCE.logConfig( "FlatLaf: Font '" + pf.psName
						+ "' was installed after the JDK loaded fonts. Font fallback (e.g. for CJK characters) is not available for it.", null );
				}

				// register in JDK
				if( pf.lazy ) {
					// keep it lazy
					List<File> files = lazyJavaFamilies.computeIfAbsent( pf.family, k -> new ArrayList<>() );
					if( !files.contains( pf.file ) )
						files.add( pf.file );
				} else
					registerInJava( pf.file );
			}
			pendingFonts = null;

			for( Map.Entry<String, List<File>> e : lazyJavaFamilies.entrySet() ) {
				List<File> files = e.getValue();
				registerFontFamilyLoader( e.getKey(), () -> {
					for( File file : files )
						registerInJava( file );
				} );
			}
		}

		static synchronized Font getAliasFont( String family, int style, int size ) {
			Map<Integer, String> styles = (familyAliases != null) ? familyAliases.get( family ) : null;
			if( styles == null )
				return null;

			String psName = styles.get( style );
			int foundStyle = style;
			if( psName == null ) {
				foundStyle = style & Font.ITALIC;
				psName = styles.get( foundStyle );
			}
			if( psName == null ) {
				foundStyle = Font.PLAIN;
				psName = styles.get( foundStyle );
			}
			if( psName == null )
				return null;

			Font font = new Font( psName, Font.PLAIN, size );
			if( foundStyle != style )
				font = font.deriveFont( style & ~foundStyle );
			return font;
		}

		private static void registerInJava( File file ) {
			try {
				Font font = Font.createFont( Font.TRUETYPE_FONT, file );
				GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont( font );
			} catch( FontFormatException | IOException ex ) {
				LoggingFacade.INSTANCE.logSevere( "FlatLaf: Failed to install font " + file, ex );
			}
		}

		/**
		 * Returns the font file for the given URL.
		 * If the URL is a file URL, the file is used directly.
		 * Otherwise (e.g. font is in a JAR) the font data is written to a file in
		 * the temporary directory.
		 * <p>
		 * CoreText reads font files lazily, so the file can not be deleted while the
		 * application is running. Therefore the file name contains a checksum and the size
		 * of the font data, and the file is reused by later application runs (and by other
		 * running applications). No temporary files accumulate, and no cleanup is necessary.
		 * The OS removes files from the temporary directory if they are not used for some days.
		 * <p>
		 * For fonts in JARs, checksum and size are taken from the JAR directory,
		 * so the font data is read only if the file does not yet exist.
		 */
		private static File getFontFile( URL url ) {
			if( "file".equals( url.getProtocol() ) ) {
				try {
					File file = Paths.get( url.toURI() ).toFile();
					return file.isFile() ? file : null;
				} catch( URISyntaxException | IllegalArgumentException ex ) {
					return null;
				}
			}

			try {
				// build file name from URL file name
				String fileName = url.getPath();
				fileName = fileName.substring( fileName.lastIndexOf( '/' ) + 1 );
				int dotIndex = fileName.lastIndexOf( '.' );
				String baseName = ((dotIndex > 0) ? fileName.substring( 0, dotIndex ) : fileName)
					.replaceAll( "[^a-zA-Z0-9_.-]", "_" );
				String ext = (dotIndex > 0) ? fileName.substring( dotIndex ) : ".ttf";
				Path dir = Paths.get( System.getProperty( "java.io.tmpdir" ), "flatlaf-fonts" );

				// for fonts in JARs, check whether file already exists (without reading font data)
				URLConnection conn = url.openConnection();
				if( conn instanceof JarURLConnection ) {
					JarEntry entry = ((JarURLConnection)conn).getJarEntry();
					if( entry != null && entry.getCrc() != -1 && entry.getSize() >= 0 ) {
						Path path = dir.resolve( buildFileName( baseName, entry.getCrc(), entry.getSize(), ext ) );
						if( isExistingFile( path, entry.getSize() ) )
							return path.toFile();
					}
				}

				// write to temporary file and compute checksum
				Files.createDirectories( dir );
				Path tempPath = Files.createTempFile( dir, baseName, ".tmp" );
				try {
					CRC32 crc = new CRC32();
					try( InputStream in = new CheckedInputStream( conn.getInputStream(), crc ) ) {
						Files.copy( in, tempPath, StandardCopyOption.REPLACE_EXISTING );
					}
					long size = Files.size( tempPath );
					Path path = dir.resolve( buildFileName( baseName, crc.getValue(), size, ext ) );
					if( isExistingFile( path, size ) )
						return path.toFile();

					// move (atomically) to target file to avoid that other processes see incomplete file
					try {
						Files.move( tempPath, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING );
					} catch( AtomicMoveNotSupportedException ex ) {
						Files.move( tempPath, path, StandardCopyOption.REPLACE_EXISTING );
					}
					return path.toFile();
				} finally {
					Files.deleteIfExists( tempPath );
				}
			} catch( IOException | RuntimeException ex ) {
				LoggingFacade.INSTANCE.logConfig( "FlatLaf: Failed to write font file for " + url, ex );
				return null;
			}
		}

		private static String buildFileName( String baseName, long crc, long size, String ext ) {
			return baseName + '-' + Long.toHexString( crc ) + '-' + size + ext;
		}

		private static boolean isExistingFile( Path path, long size ) throws IOException {
			if( !Files.isRegularFile( path ) || Files.size( path ) != size )
				return false;

			// update modification time so that OS does not remove it
			path.toFile().setLastModified( System.currentTimeMillis() );
			return true;
		}

		private static int styleFromSubfamily( String subfamily ) {
			int style = Font.PLAIN;
			if( subfamily.contains( "Bold" ) )
				style |= Font.BOLD;
			if( subfamily.contains( "Italic" ) || subfamily.contains( "Oblique" ) )
				style |= Font.ITALIC;
			return style;
		}
	}
}
