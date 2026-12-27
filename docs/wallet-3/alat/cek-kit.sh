#!/bin/bash
# cek-kit.sh [--widget] FOLDER...   Mencari nilai mentah, komponen Material, dan UI 2.0 di layar 3.0. Keluar 1 kalau ada temuan.
# Folder ui/kit dan uji tidak diperiksa, kecuali ui/kit/filter atau ui/kit/pin yang diminta sendiri (Pdf*.kt di sana tidak). Pengecualian yang sah: tulis "// kit-ok: alasan" di baris itu.
# --widget: untuk modul widget/ (Glance, RemoteViews tidak bisa memakai Kit): warna dan huruf mentah boleh, nilainya dari layar/widget.md. Sisanya tetap diperiksa.
# Jalan di Linux dan macOS (bash 3.2, awk dan grep POSIX).
export LC_ALL=C
W=; [ "$1" = --widget ] && { W=1; shift; }
[ $# -eq 0 ] && { echo "pakai: cek-kit.sh [--widget] FOLDER..."; exit 2; }
for d in "$@"; do [ -e "$d" ] || { echo "GAGAL: $d tidak ada"; exit 2; }; done
F=$(for d in "$@"; do case "$d" in */ui/kit/filter*|*/ui/kit/pin*) x='/Pdf[A-Za-z]*\.kt$';; *) x='/ui/kit/';; esac
  find "$d" -type f -name '*.kt' | grep -vE "/(test|testDebug|androidTest)/|/build/|$x"; done | sort -u)
[ -z "$F" ] && { echo "GAGAL: tidak ada berkas .kt yang bisa diperiksa di $*"; exit 2; }
# Kode tanpa komentar, satu baris per perintah: baris yang berakhir ( atau = disambung dengan baris berikutnya.
# Baris gerak@ = pemanggilan gerak yang memakai bawaan Compose (spring).
K=$(echo "$F" | tr '\n' '\0' | xargs -0 awk '
function keluar(){ if(buf!="") print berkas ":" awal ":" buf; buf="" }
function tutup(  s,k,i,c,koma){ s=isi; gsub(/label *= *"[^"]*"/,"",s); k=0; koma=0
  for(i=1;i<=length(s);i++){ c=substr(s,i,1); if(c ~ /[({[]/)k++; else if(c ~ /[]})]/)k--; else if(c=="," && !k && substr(s,i+1) ~ /[^ ,]/)koma=1 }
  if(nama ~ /^(fade|scale|slide|expand|shrink)/ && s ~ /[^ ]/ && s !~ /=/)return
  if(s !~ /animationSpec|kitTween|kitTap|kitFade|snap\(|transitionSpec|enter *=|exit *=/ && (nama !~ /AsState|animateTo/ || !koma)) print berkas ":" mulai ":gerak@" nama "(" substr(s,1,60) ")" }
FNR==1{ keluar(); berkas=FILENAME; blok=0; mentah=0; dalam=0 }
{ asli=$0; o=""; teks=0; n=length(asli)
  for(i=1;i<=n;i++){ c=substr(asli,i,1); d=substr(asli,i,2); t=substr(asli,i,3)
    if(blok){ if(d=="*/"){blok=0;i++}; continue }
    if(mentah){ if(t=="\"\"\""){mentah=0;i+=2;o=o "\""}else o=o c; continue }
    if(teks){ o=o c; if(c=="\\"){i++;o=o substr(asli,i,1)}else if(c=="\"")teks=0; continue }
    if(d=="//")break
    if(d=="/*"){blok=1;i++;continue}
    if(t=="\"\"\""){mentah=1;i+=2;o=o "\"";continue}
    if(c=="\"")teks=1
    o=o c }
  if(asli ~ /kit-ok: *[^ ]/){ print berkas ":" FNR ":izin@"; o="" }
  sub(/^[ \t]+/,"",o); sub(/[ \t]+$/,"",o); if(o=="")next
  s=o; if(dalam || (buf o) ~ /AsState|animate|ransition|Crossfade|AnimatedContent/)gsub(/label *= *"[^"]*"/,"label",o)
  if(buf==""){awal=FNR;buf=o}else buf=buf " " o
  while(length(s)){ if(!dalam){ if(!match(s,/(animate[A-Z][A-Za-z]*|Crossfade|AnimatedContent|AnimatedVisibility|fadeIn|fadeOut|scaleIn|scaleOut|slideIn[A-Za-z]*|slideOut[A-Za-z]*|expand[HVI][A-Za-z]*|shrink[HVO][A-Za-z]*)(<[^>]*>)?\(/))break
      nama=substr(s,RSTART,RLENGTH-1); pre=RSTART>1?substr(s,RSTART-1,1):""; s=substr(s,RSTART+RLENGTH); if(pre ~ /[A-Za-z0-9_]/ || nama ~ /^kit|Scroll|Decay/)continue
      dalam=1; isi=""; mulai=FNR }
    q=0; for(i=1;i<=length(s);i++){ c=substr(s,i,1); if(q){ if(c=="\\")i++; else if(c=="\"")q=0 } else if(c=="\"")q=1; else if(c=="(")dalam++; else if(c==")"){dalam--; if(!dalam)break} }
    isi=isi substr(s,1,i-1) " "; if(dalam)break
    s=substr(s,i+1); tutup() }
  if(buf !~ /[(=]$/)keluar() }
END{keluar()}' | sed 's/import com\.ivy\.legacy\.ui\.kit\.[A-Za-z*]*/import/')  # penghubung model 2.0 ke kit, sah
n=0
c(){ local r; [ -n "$W" ] && case "$1" in "warna mentah"*|"huruf mentah"*) return;; esac; r=$(printf '%s\n' "$K" | grep -E ":[0-9]+:(.*[^A-Za-z0-9_])?($2)"); [ -z "$r" ] && return; echo "== $1"; echo "$r" | cut -c1-240; n=$((n+$(echo "$r" | wc -l))); }
A='[^A-Za-z0-9_]'
c "warna mentah, pakai Kit.colors" "Color\( *(0x|[a-z]+ *=|[0-9])|Color\.(Red|Green|Blue|Gray|LightGray|DarkGray|Black|White|Yellow|Cyan|Magenta|hsl|hsv)|colorResource\(|toColorInt\(|parseColor\("
c "tema Material atau UI 2.0, pakai Kit" 'MaterialTheme|UI\.(colors|typo|shapes)|IvyTheme|Theme\.(colors|typo)|dynamic(Light|Dark)ColorScheme|import com\.ivy\.(design\.(l0_system|l1_buildingBlocks|l2_components|system)|wallet\.ui\.theme|legacy\.(ui|legacy)|ui\.component)\.'
c "huruf mentah, pakai Kit.type" "[0-9)]f?\.(sp|em)($A|\$)|[0-9]+(\.[0-9]+)?f?\.(sp|em)($A|\$)|FontWeight|fontSize *=|fontWeight *=|letterSpacing *=|lineHeight *=|FontFamily|TextStyle\("
c "gerak mentah, pakai KitCurve dan KitTime" "spring(<[^>]*>)?\(|Spring\.|[a-z]*[bB]ouncy|(tween|keyframes)(<[^>]*>)?\(|(FastOutSlowIn|LinearOutSlowIn|FastOutLinearIn|EaseIn|EaseOut|EaseInOut)[A-Za-z]*|CubicBezierEasing\(|(slideIn|slideOut|expandIn|expandH|expandV|shrinkOut|shrinkH|shrinkV)[A-Za-z]* *\{"
c "gerak tanpa kitTween (bawaan Compose = spring)" 'gerak@.*'
c "komponen Material, pakai Kit (hanya Icon yang boleh)" 'androidx\.compose\.material3?\.([^I]|I[^c]|Ic[^o]|Ico[^n]|Icon[A-Za-z(])|android\.widget\.Toast'
c "ikon, pakai KitIcons" 'Icons\.(Default|Filled|Outlined|Rounded|Sharp|AutoMirrored)|R\.drawable\.([^k]|k[^i]|ki[^t]|kit[^_])'
c "ripple, pakai komponen Kit" "ripple\(|rememberRipple|LocalRippleConfiguration"
c "jendela sendiri, pakai KitSheet, ConfirmPopup, KitToast" 'androidx\.compose\.ui\.window\.(Dialog|Popup)|Toast\.makeText'
c "teks mentah, pakai stringResource" "(BasicText|Text|Kit[A-Z][A-Za-z]*|BarTitle|BigNumber|DetailRow|SwitchRow|ConfirmPopup|HoldConfirm|DayHeader|IconTip)\( *\"[^\"]*[A-Za-z]{2}|(text|title|subtitle|value|subvalue|placeholder|hint|contentDescription|stateDescription|onClickLabel|confirm|cancel) *= *\"([^\"\$]*[A-Za-z]{2}|[^\"]*[ }][A-Za-z]{2})|label *= *\"[A-Z][A-Za-z ]*\""
c "kunci teks lama, pakai k3_" 'R\.(string|plurals)\.([^k]|k[^3]|k3[^_])'
c "bayangan elevasi, pakai Kit.shadow" '(drop|inner)Shadow\(|shadow\(|[a-zA-Z]*[eE]levation *=|shadowElevation'
B=$(printf '\360\237'); T=$(printf '\302\267'); P=$(printf '\342\200\224'); E=$(printf '\342\200\223')
c "tanda terlarang di teks (titik tengah, tanda pisah, emoji, minus -)" "\"[^\"]*($T|$P|$E|$B)[^\"]*\"|\"-\\$"
z=$(printf '%s\n' "$K" | grep -c ':izin@'); [ "$z" -gt 0 ] && echo "PERLU DILIHAT: $z baris memakai kit-ok" && printf '%s\n' "$K" | grep ':izin@' | sed 's/:izin@//'
[ -z "$W" ] && [ $n -gt 0 ] && echo "$F" | grep -qE "(^|/)widget/[a-z-]+/src/" && echo "Berkas modul widget/ diperiksa tersendiri: cek-kit.sh --widget widget"
[ $n -eq 0 ] && echo "LOLOS: 0 temuan di $(echo "$F" | wc -l | tr -d ' ') berkas" && exit 0
echo "GAGAL: $n temuan"; exit 1
