#!/bin/bash
# Tai thu vien JSch (jar nhi phan, khong co trong repo GitHub vi push qua API chi cho file text).
# Chay 1 lan truoc khi build bang build-manual.sh (can mang).
set -e
mkdir -p app/libs
curl -L -o app/libs/jsch-0.1.55.jar \
  https://repo.maven.apache.org/maven2/com/jcraft/jsch/0.1.55/jsch-0.1.55.jar
sha256sum app/libs/jsch-0.1.55.jar
# SHA256 dung: d492b15a6d2ea3f1cc39c422c953c40c12289073dbe8360d98c0f6f9ec74fc44
echo "Xong. Gio chay: bash build-manual.sh"
