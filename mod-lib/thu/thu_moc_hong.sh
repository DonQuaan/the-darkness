#!/usr/bin/env bash
# Thử ngược cổng kiem_moc.sh: bản đúng phải qua, mỗi bản làm hỏng phải bị cổng từ chối bằng "moc HONG".
#   bash mod-lib/thu/thu_moc_hong.sh
set -eu
LIB=$(cd "$(dirname "$0")/.." && pwd)
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
MIX=src/dqlib/mixin/LoadFromResourceMixin.java
LOI=0

# thu <tên> <mong: dat|hong> <tệp> <biểu thức sed>
thu(){
	local d="$T/$1" rc=0 ra
	mkdir "$d"; cp -r "$LIB/src" "$d/src"; cp "$LIB/dqlib.mixins.json" "$LIB/fabric.mod.json" "$d/"
	if [ -n "$3" ]; then
		cp "$d/$3" "$T/truoc"
		sed -i "$4" "$d/$3"
		if cmp -s "$T/truoc" "$d/$3"; then echo "TRUOT $1: sed khong doi gi"; LOI=1; return; fi
	fi
	ra=$(bash "$LIB/thu/kiem_moc.sh" "$d" 2>&1) || rc=$?
	if { [ "$2" = dat ] && [ $rc = 0 ]; } || { [ "$2" = hong ] && [ $rc = 1 ] && grep -q 'moc HONG' <<<"$ra"; }; then
		echo "DAT   $1: rc=$rc $(grep -m1 -o 'moc HONG.\{0,110\}' <<<"$ra" || true)"
	else
		echo "TRUOT $1: rc=$rc"; tail -n 3 <<<"$ra"; LOI=1
	fi
}

thu dung            dat  "" ""
thu ordinal         hong $MIX 's/value = "INVOKE",/value = "INVOKE", ordinal = 1,/'
thu shift_by        hong $MIX 's/value = "INVOKE",/value = "INVOKE", shift = At.Shift.BY, by = 3,/'
thu sai_chu_thich   hong $MIX 's/@WrapOperation(/@com.llamalad7.mixinextras.injector.ModifyExpressionValue(/'
thu sai_mo_ta       hong $MIX 's/Resource;)Lcom\/mojang\/datafixers/Resource;I)Lcom\/mojang\/datafixers/'
thu bo_quay_ve      hong $MIX 's/return SuaLoot.giaiMa(khoa, goc, ma, ops, json);/return goc.call(ma, ops, SuaLoot.sua(khoa, ops, json));/'
thu khong_static    hong $MIX 's/private static DataResult/private DataResult/'
thu thieu_mixins    hong fabric.mod.json '/"mixins":/d'
thu mixins_rong     hong fabric.mod.json 's/"mixins": \["dqlib.mixins.json"\]/"mixins": []/'
[ $LOI = 0 ] && echo "thu nguoc kiem_moc: DAT" || { echo "thu nguoc kiem_moc: TRUOT" >&2; exit 1; }
