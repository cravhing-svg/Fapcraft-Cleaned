#!/bin/sh
# Run from the repo root (the folder that contains src/):
#   unzip -o ellie-merge-patch-v2.zip && sh apply_patch.sh
J=src/main/java/com/trolmastercard/sexmod
# offline purge: delete the network classes (nothing else in your cleaned mod uses them)
rm -f $J/reskin/UpdateChecker.java $J/reskin/ModelDownloadManager.java $J/reskin/ModelDownloadScreen.java \
      $J/reskin/PackDownloader.java $J/reskin/ArchiveIndex.java $J/util/UpdateNotice.java
rm -f src/test/java/com/trolmastercard/sexmod/reskin/UpdateCheckerTest.java \
      src/test/java/com/trolmastercard/sexmod/reskin/ArchiveIndexTest.java \
      src/test/java/com/trolmastercard/sexmod/reskin/ModelDownloadManagerTest.java \
      src/test/java/com/trolmastercard/sexmod/reskin/ModelDownloadManagerIntegrationTest.java
echo "patch applied"
