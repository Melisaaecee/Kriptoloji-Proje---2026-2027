
# Java terminal çıktısını UTF-8 olarak ayarla.
$env:JAVA_TOOL_OPTIONS="-Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8"

# JavaFX arayüzünü başlat.
.\mvnw.cmd -pl arayuz javafx:run
