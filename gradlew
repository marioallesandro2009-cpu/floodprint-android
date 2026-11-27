#!/bin/sh
# Minimal POSIX Gradle wrapper launcher.
APP_HOME=$(cd "${0%/*}" > /dev/null && pwd -P) || exit
if [ -n "$JAVA_HOME" ]; then
    JAVACMD=$JAVA_HOME/bin/java
else
    JAVACMD=java
fi
exec "$JAVACMD" -Xmx64m -Xms64m $JAVA_OPTS $GRADLE_OPTS \
    "-Dorg.gradle.appname=${0##*/}" \
    -jar "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" "$@"
