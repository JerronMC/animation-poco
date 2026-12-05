#!/usr/bin/env bash
# Builds the standard Android folder layout from the flat files. Used by GitHub Actions.
set -e
O=build_out
M=$O/app/src/main
rm -rf "$O"
mkdir -p "$M/java/com/animationpoco/app" "$M/res/xml" "$M/res/values" "$M/res/mipmap-xxxhdpi"
cp settings.gradle build.gradle gradle.properties "$O/"
cp app.gradle "$O/app/build.gradle"
cp ./*.java "$M/java/com/animationpoco/app/"
cp AndroidManifest.xml "$M/"
cp accessibility_service_config.xml "$M/res/xml/"
cp strings.xml "$M/res/values/"
cp ic_launcher.png "$M/res/mipmap-xxxhdpi/"
echo "Project assembled in $O"
