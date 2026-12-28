# Muat di awal tiap shell, dari akar repo: . docs/wallet-3/alat/env.sh
# b = baca bagian spec (b 08 kepala 1.   b layar/akun Data), g = gradle ringkas: LULUS atau galat, log di $L
export ANDROID_HOME=${ANDROID_HOME:-/opt/android-sdk}
export WALLET_HASIL=${WALLET_HASIL:-/tmp/wallet-hasil}
mkdir -p "$WALLET_HASIL"
L=${L:-$WALLET_HASIL/g.log}
b(){ f=docs/wallet-3/$1; shift; [ -f $f.md ] && f=$f.md || f=$(ls $f*.md); awk -v k="$*" 'BEGIN{n=split(k,w," ");p=!n;for(i in w)if(w[i]=="kepala")p=1} n&&/^## /{p=0;for(i in w)if(index($0,w[i]))p=1} p' $f; }
g(){ flock "$WALLET_HASIL/g.lock" ./gradlew "$@" -q --console=plain >$L 2>&1 && echo LULUS || { grep -E '^e: |error:|FAILED|Error' $L | head -20; tail -5 $L; false; }; }
