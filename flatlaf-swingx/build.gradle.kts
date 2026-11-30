/*
 * Copyright 2019 FormDev Software GmbH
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

plugins {
	`java-library`
	`flatlaf-toolchain`
	`flatlaf-module-info`
	`flatlaf-publish`
	id("biz.aQute.bnd.builder") version "7.5.0"
}

dependencies {
	implementation( project( ":flatlaf-core" ) )

	// use compileOnly() because there are various SwingX libraries available on Maven Central
	compileOnly( libs.swingx.all )

	testImplementation( libs.swingx.all )
	testImplementation( libs.junit )
	testRuntimeOnly( libs.junit.launcher )
}

flatlafModuleInfo {
	dependsOn( ":flatlaf-core:jar" )
}

java {
	withSourcesJar()
	withJavadocJar()
}

tasks {
	jar {
		extensions.configure<aQute.bnd.gradle.BundleTaskExtension> {
			bnd("""
				Export-Package: com.formdev.flatlaf.swingx*
				Require-Capability: osgi.extender;filter:="(osgi.extender=osgi.serviceloader.registrar)"
				Provide-Capability: osgi.serviceloader;osgi.serviceloader=com.formdev.flatlaf.FlatDefaultsAddon
			""".trimIndent())
		}

	}
	test {
		useJUnitPlatform()
		testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
	}
}

flatlafPublish {
	artifactId = "flatlaf-swingx"
	name = "FlatLaf addon for SwingX"
	description = "Flat Look and Feel addon for SwingX"
}
