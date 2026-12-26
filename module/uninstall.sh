#!/system/bin/sh
for pkg in com.movtery.zalithlauncher.v2 com.movtery.zalithlauncher.v2.debug; do
  rm -rf /data/data/$pkg/files/vulith /data/user/*/$pkg/files/vulith
done
