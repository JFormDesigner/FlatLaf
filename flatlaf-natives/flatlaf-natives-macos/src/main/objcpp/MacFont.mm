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

#import <Cocoa/Cocoa.h>
#import <CoreText/CoreText.h>
#import <jni.h>
#import "JNIUtils.h"
#import "com_formdev_flatlaf_ui_FlatNativeMacLibrary.h"

/**
 * @author Karl Tauber
 */

// declare internal methods
static NSString* getLegacyName( CTFontRef font, UInt16 nameID );


extern "C"
JNIEXPORT jobjectArray JNICALL Java_com_formdev_flatlaf_ui_FlatNativeMacLibrary_registerFont
	( JNIEnv* env, jclass cls, jstring fontPath )
{
	JNI_COCOA_ENTER()

	NSString* path = JavaToNSString( env, fontPath );
	if( path == NULL )
		return NULL;

	NSURL* url = [NSURL fileURLWithPath:path];

	// Register font file for this process in CoreText.
	// If this is done before the JDK enumerates the available fonts,
	// the JDK loads the font as sun.font.CFont, which supports CoreText font fallback
	// (e.g. for CJK characters).
	//
	// Note: CoreText reads the font file lazily, so the file must not be deleted
	//       while the application is running.
	CFErrorRef error = NULL;
	bool result = CTFontManagerRegisterFontsForURL( (CFURLRef) url, kCTFontManagerScopeProcess, &error );
	if( error != NULL ) {
		// already registered (e.g. same font installed twice) is not an error for us
		if( CFErrorGetCode( error ) == kCTFontManagerErrorAlreadyRegistered )
			result = true;
		CFRelease( error );
	}
	if( !result )
		return NULL;

	// get names of fonts in file
	CFArrayRef descriptors = CTFontManagerCreateFontDescriptorsFromURL( (CFURLRef) url );
	if( descriptors == NULL )
		return NULL;

	NSMutableArray* names = [NSMutableArray array];
	CFIndex count = CFArrayGetCount( descriptors );
	for( CFIndex i = 0; i < count; i++ ) {
		CTFontDescriptorRef desc = (CTFontDescriptorRef) CFArrayGetValueAtIndex( descriptors, i );
		CTFontRef font = CTFontCreateWithFontDescriptor( desc, 0, NULL );
		if( font == NULL )
			continue;

		NSString* psName = [(NSString*) CTFontCopyPostScriptName( font ) autorelease];
		NSString* family = getLegacyName( font, 1 );
		NSString* subfamily = getLegacyName( font, 2 );
		CFRelease( font );

		if( psName == NULL || family == NULL )
			continue;
		[names addObject:psName];
		[names addObject:family];
		[names addObject:(subfamily != NULL) ? subfamily : @""];
	}
	CFRelease( descriptors );

	// convert to Java string array
	jclass stringClass = env->FindClass( "java/lang/String" );
	jobjectArray array = env->NewObjectArray( [names count], stringClass, NULL );
	if( array == NULL )
		return NULL;
	for( NSUInteger i = 0; i < [names count]; i++ ) {
		jstring str = NSToJavaString( env, names[i] );
		env->SetObjectArrayElement( array, i, str );
		env->DeleteLocalRef( str );
	}
	return array;

	JNI_COCOA_EXIT()
	return NULL;
}

/**
 * Gets a name from the 'name' table of the font.
 * Same lookup as in the JDK (sun.font.TrueTypeFont): Windows platform (3),
 * preferring English (US) language.
 *
 * nameID 1 is the "legacy" family name (e.g. "Inter SemiBold"),
 * nameID 2 is the "legacy" subfamily name (e.g. "Regular", "Bold", "Italic" or "Bold Italic").
 * CoreText uses the typographic family name (nameID 16; e.g. "Inter").
 */
static NSString* getLegacyName( CTFontRef font, UInt16 nameID ) {
	CFDataRef table = CTFontCopyTable( font, kCTFontTableName, kCTFontTableOptionNoOptions );
	if( table == NULL )
		return NULL;

	const UInt8* data = CFDataGetBytePtr( table );
	CFIndex length = CFDataGetLength( table );
	NSString* result = NULL;

	#define U16( offset ) ((UInt16) ((data[offset] << 8) | data[(offset) + 1]))

	if( length >= 6 ) {
		UInt16 count = U16( 2 );
		UInt16 stringOffset = U16( 4 );
		CFIndex bestRecord = -1;
		for( UInt16 i = 0; i < count; i++ ) {
			CFIndex r = 6 + i * 12;
			if( r + 12 > length )
				break;
			UInt16 platformID = U16( r );
			UInt16 encodingID = U16( r + 2 );
			UInt16 languageID = U16( r + 4 );
			if( U16( r + 6 ) != nameID || platformID != 3 || (encodingID != 0 && encodingID != 1) )
				continue;
			if( bestRecord < 0 || languageID == 0x409 )
				bestRecord = r;
			if( languageID == 0x409 )
				break;
		}

		if( bestRecord >= 0 ) {
			CFIndex strLength = U16( bestRecord + 8 );
			CFIndex strOffset = stringOffset + U16( bestRecord + 10 );
			if( strOffset + strLength <= length ) {
				result = [[[NSString alloc] initWithBytes:data + strOffset
					length:strLength encoding:NSUTF16BigEndianStringEncoding] autorelease];
			}
		}
	}

	#undef U16

	CFRelease( table );
	return result;
}
