#!/bin/bash
# pasang.sh data|kit|ikon   Menyalin paket ke tempatnya di repo, menurut kode/README.md. Jalankan dari akar repo. Aman diulang: hanya kit-kerangka dan navigasi yang tidak menimpa berkas yang sudah ada.
set -eu
W=$(cd "$(dirname "$0")/.." && pwd)
[ -f settings.gradle.kts ] || { echo "Jalankan dari akar repo"; exit 1; }
sal() { d=$1; shift; mkdir -p "$d"; cp "$@" "$d/"; }
# Tanda tangan: isinya ditulis pekerja, jadi berkas yang sudah ada dilewati
baru() { d=$1; shift; mkdir -p "$d"; for f; do [ -e "$d/$(basename "$f")" ] || cp "$f" "$d/"; done; }
UI=shared/ui/core/src/main; KIT=$UI/java/com/ivy/ui/kit; C=shared/data/core/src D=shared/domain/src
case "${1:-}" in
data)
  sal $C/main/java/com/ivy/data/db/migration "$W"/kode/data/Migration133to134_Wallet3.kt
  sal $C/main/java/com/ivy/data/db/entity "$W"/kode/data/SavingsGoalEntity.kt
  sal $C/androidTest/java/com/ivy/data/db "$W"/kode/data/Migration133to134Test.kt
  sal shared/data/model/src/main/kotlin/com/ivy/data/model "$W"/kode/data/OpeningBalance.kt
  sal $D/main/java/com/ivy/domain/money "$W"/kode/data/*Rules.kt
  sal $D/test/java/com/ivy/domain/money "$W"/kode/data/*RulesTest.kt
  for d in values values-in values-id; do sal $UI/res/$d "$W"/teks/$d/*.xml; done ;;
kit)
  sal $KIT "$W"/kode/*.kt "$W"/aset/kode/*.kt
  sal $KIT/benda "$W"/kode/benda/*.kt "$W"/kode/widget/*.kt
  for d in model frame component input filter; do baru $KIT/$d "$W"/kode/kit-kerangka/$d/*.kt; done
  baru shared/ui/navigation/src/main/java/com/ivy/navigation "$W"/kode/navigasi/*.kt
  baru temp/legacy-code/src/main/java/com/ivy/legacy/ui/kit "$W"/kode/kit-kerangka/legacy/*.kt
  sal $UI/res/drawable "$W"/aset/drawable/*.xml "$W"/aset/logo-layanan/*.xml
  sal $UI/res/drawable-nodpi "$W"/aset/benda/*.png "$W"/aset/widget/drawable-nodpi/* "$W"/aset/ikon-aplikasi/drawable-nodpi/*
  sal $UI/res/font "$W"/aset/font/*.ttf
  sal $UI/res/values "$W"/aset/values/*.xml
  for d in values-in values-id; do sal $UI/res/$d "$W"/aset/values-in/*.xml; done
  for d in values values-in values-id; do sal $UI/res/$d "$W"/teks/$d/*.xml; done
  L=shared/ui/logo; sal $L/src/main/res/drawable "$W"/aset/logo-bank/drawable/*.xml; sal $L "$W"/aset/logo-bank/LISENSI.md
  printf 'plugins {\n    id("ivy.feature")\n}\n\nandroid {\n    namespace = "com.ivy.ui.logo"\n}\n' > $L/build.gradle.kts
  T=shared/ui/testing/src; sal $T/main/java/com/ivy/ui/testing/kit "$W"/kode/uji/{KitFixture,KitFixtureHistory,KitFixtureDomain,KitFixtureStates,KitShot}.kt
  sal $T/test/java/com/ivy/ui/testing/kit "$W"/kode/uji/KitShotTest.kt
  sal docs/licenses "$W"/aset/lisensi/*.txt; cp "$W"/aset/font/inter-LICENSE.txt docs/licenses/inter.txt ;;
ikon)
  A=app/src/main/res; for d in drawable values mipmap-anydpi mipmap-xxxhdpi; do sal $A/$d "$W"/aset/ikon-aplikasi/$d/*; done
  mv $A/drawable/kit_notification.xml $UI/res/drawable/ ;;
*) echo "pasang.sh data|kit|ikon"; exit 1 ;;
esac
git status --short 2>/dev/null | wc -l | sed 's/$/ jalur berubah/'
