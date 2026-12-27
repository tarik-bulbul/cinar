#!/bin/bash
# sonuc klasörünü geçici bir dala koyar
rm -rf /tmp/s && mkdir /tmp/s && cp -r sonuc /tmp/s/ && cd /tmp/s && git init -q -b "$1" && git add -A
git -c user.name=deneme -c user.email=deneme@localhost commit -qm sonuc
git push -qf "https://x-access-token:$TOKEN@github.com/$GITHUB_REPOSITORY" "$1"
