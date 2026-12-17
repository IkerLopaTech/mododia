#!/system/bin/sh
# install_modo.sh - instala o app no celular via USB
adb install -r "$1" 2>&1 | tail -20