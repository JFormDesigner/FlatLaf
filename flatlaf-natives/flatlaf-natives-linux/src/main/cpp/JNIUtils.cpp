/*
 * Copyright 2024 FormDev Software GmbH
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

// avoid inlining of printf()
#define _NO_CRT_STDIO_INLINE

#include <dlfcn.h>
#include "JNIUtils.h"

/**
 * @author Karl Tauber
 */

//---- class AutoReleaseStringUTF8 --------------------------------------------

AutoReleaseStringUTF8::AutoReleaseStringUTF8( JNIEnv* _env, jstring _javaString, bool _deleteLocalRef ) {
	env = _env;
	javaString = _javaString;
	deleteLocalRef = _deleteLocalRef;
	chars = NULL;
	if( javaString == NULL )
		return;

	// convert UTF-16 to standard UTF-8
	// (GetStringUTFChars() would return "modified UTF-8")
	const jchar* utf16 = env->GetStringChars( javaString, NULL );
	if( utf16 != NULL ) {
		jsize length = env->GetStringLength( javaString );
		chars = g_utf16_to_utf8( reinterpret_cast<const gunichar2*>( utf16 ), length, NULL, NULL, NULL );
		env->ReleaseStringChars( javaString, utf16 );
	}

	// fallback if Java string contains unpaired surrogates (invalid UTF-16)
	if( chars == NULL ) {
		const char* modifiedUtf8 = env->GetStringUTFChars( javaString, NULL );
		if( modifiedUtf8 != NULL ) {
			chars = g_strdup( modifiedUtf8 );
			env->ReleaseStringUTFChars( javaString, modifiedUtf8 );
		}
	}
}

AutoReleaseStringUTF8::~AutoReleaseStringUTF8() {
	g_free( chars );
	if( deleteLocalRef && javaString != NULL )
		env->DeleteLocalRef( javaString );
}

//---- helper -----------------------------------------------------------------

jstring newJavaStringUTF8( JNIEnv* env, const gchar* str ) {
	if( str == NULL )
		return NULL;

	glong length = 0;
	gunichar2* utf16 = g_utf8_to_utf16( str, -1, NULL, &length, NULL );
	if( utf16 == NULL )
		return NULL;

	jstring jstr = env->NewString( reinterpret_cast<const jchar*>( utf16 ), static_cast<jsize>( length ) );
	g_free( utf16 );
	return jstr;
}

//---- JNI methods ------------------------------------------------------------

extern "C"
JNIEXPORT jboolean JNICALL Java_com_formdev_flatlaf_ui_FlatNativeLinuxLibrary_isLibAvailable
	( JNIEnv* env, jclass cls, jstring libname )
{
	AutoReleaseStringUTF8 clibname( env, libname );

	void* lib = dlopen( clibname, RTLD_LAZY );
	if( lib == NULL )
		return false;

	dlclose( lib );
	return true;
}
