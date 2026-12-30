#!/bin/sh
# Builds OpenPhotex for Java and puts it in vendor/, which pom.xml uses as a Maven repository.
# The version carries the jar's hash, so Maven never serves an older copy from its cache.
# Usage: scripts/vendor-openphotex.sh [path to the OpenPhotex repository]
set -eu
root=$(cd "$(dirname "$0")/.." && pwd)
source=${1:-$root/../OpenPhotex}/java
(cd "$source" && mvn -q ${MVN_FLAGS:-} -DskipTests package)
base=$(sed -n 's:.*<version>\(.*\)</version>.*:\1:p' "$source/pom.xml" | head -1)
jar=$source/target/openphotex-$base.jar
# The entries' contents, not the zip's dates.
hash=$(cd "$source/target/classes" && find . -type f | LC_ALL=C sort | xargs shasum | shasum | cut -c1-8)
version=$base-$hash
rm -rf "$root/vendor/io/github/juanputrerasm/openphotex"
target=$root/vendor/io/github/juanputrerasm/openphotex/$version
mkdir -p "$target"
cp "$jar" "$target/openphotex-$version.jar"
cat > "$target/openphotex-$version.pom" <<POM
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>io.github.juanputrerasm</groupId>
  <artifactId>openphotex</artifactId>
  <version>$version</version>
  <licenses><license><name>Apache-2.0</name></license></licenses>
</project>
POM
sed "s:<openphotex.version>.*</openphotex.version>:<openphotex.version>$version</openphotex.version>:" "$root/pom.xml" > "$root/pom.xml.tmp"
mv "$root/pom.xml.tmp" "$root/pom.xml"
echo "vendor: openphotex $version"
