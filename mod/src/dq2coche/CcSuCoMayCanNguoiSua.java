package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dqchung.*;
import dqmay.MayApi;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** Sự cố máy farm: người chơi ở cạnh máy đủ lâu thì máy kẹt (bấm sửa) hoặc bị chuột quái chui vào (diệt), xong thì có quà nhỏ. Máy vẫn chạy. */
public final class CcSuCoMayCanNguoiSua implements CoChe {
	private static final Map<UUID, String> CHUOT = new HashMap<>(); // chuột đang sống, trỏ về máy của nó
	private KhungCoChe k;
	@Override public void mo(KhungCoChe khung) {
		k = khung;
		k.dongServer(CHUOT::clear); k.moiNguoi(20, this::chay);
		k.dungKhoi((p, tay, cham) -> tay == InteractionHand.MAIN_HAND && sua(p, cham.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS);
		k.haQuai((p, e, nguon) -> {
			String kh = CHUOT.remove(e.getUUID()); JsonObject o = kh == null ? null : may().getAsJsonObject(kh); if (o == null || !chu(o).equals("chuot")) return;
			o.addProperty("con", so(o, "con") - 1); k.ghi();
			if (so(o, "con") <= 0) xong(p, o);
			else k.nhanh(p, "Còn " + so(o, "con") + " con chuột quái trong máy.", ChatFormatting.YELLOW);
		});
		k.trang("minecraft:iron_pickaxe", (p, man) -> {
			man.them(Khoi.dong("Chơi cạnh máy farm đủ " + k.nguyen("lau", 12000) / 1200 + " phút thì máy gặp sự cố. Sửa xong được ngọc lục bảo, thỉnh thoảng là kim cương (chậm nhất lần thứ " + k.nguyen("chac_quy", 5) + " là có), tối đa " + k.nguyen("tran_gio", 3) + " lần mỗi giờ chơi. Bạn đã sửa " + HoSo.docSo(p, k.khoa("sua")) + " lần."));
			may().entrySet().stream().filter(e -> !chu(e.getValue().getAsJsonObject()).isEmpty() && CcNangCapMayBangLoi.conMay(e.getKey(), MayApi::hopMay)).limit(10).forEach(e -> {
				JsonObject o = e.getValue().getAsJsonObject(); man.them(Khoi.muc((chu(o).equals("ket") ? "Kẹt trục, tìm chỗ bốc khói quanh " : "Chuột quái ở máy quanh ") + so(o, "x") + " " + so(o, "y") + " " + so(o, "z")).mon("minecraft:redstone_torch"));
			}); }, (p, nut) -> {});
	}
	private void chay(ServerPlayer p) {
		int[] h = CcNangCapMayBangLoi.may(MayApi.hopMay(chieu(p)), p.getBlockX(), p.getBlockY(), p.getBlockZ(), k.nguyen("le", 12)); if (h == null || Guc.dangGuc(p)) return;
		ServerLevel w = (ServerLevel) p.level(); boolean hoaBinh = w.getDifficulty() == Difficulty.PEACEFUL; String kh = CcNangCapMayBangLoi.khoaMay(chieu(p), h);
		if (!may().has(kh)) { JsonObject m = new JsonObject(); m.addProperty("loai", ""); m.addProperty("chay", 0); m.addProperty("lan", 0); may().add(kh, m); } JsonObject o = may().getAsJsonObject(kh);
		if (chu(o).isEmpty()) {
			o.addProperty("chay", so(o, "chay") + 20); k.ghi();
			if (so(o, "chay") < k.nguyen("lau", 12000)) return;
			BlockPos cho = choKet(p, w, new BlockPos(Math.clamp(p.getBlockX(), h[0], h[3]), Math.clamp(p.getBlockY(), h[1], h[4]), Math.clamp(p.getBlockZ(), h[2], h[5])));
			if (cho == null) return; // chưa thấy chỗ để tay vào, đợi người chơi đứng gần hơn
			o.addProperty("loai", suCo(so(o, "lan"), hoaBinh)); o.addProperty("con", k.nguyen("chuot", 3)); o.addProperty("bam", 0); o.addProperty("x", cho.getX()); o.addProperty("y", cho.getY()); o.addProperty("z", cho.getZ());
		} else if (chu(o).equals("ket")) {
			w.sendParticles(ParticleTypes.LARGE_SMOKE, so(o, "x") + 0.5, so(o, "y") + 1.1, so(o, "z") + 0.5, 6, 0.2, 0.2, 0.2, 0.01);
			k.nhanh(p, "Máy kẹt! Bấm chuột phải " + k.nguyen("sua", 3) + " lần vào chỗ bốc khói.", ChatFormatting.GOLD);
		} else {
			CHUOT.entrySet().removeIf(e -> e.getValue().equals(kh) && !(w.getEntity(e.getKey()) instanceof LivingEntity l && l.isAlive()));
			if (hoaBinh) o.addProperty("loai", "ket");
			else if (!CHUOT.containsValue(kh)) tha(p, w, kh, so(o, "con"));
		}
	}
	private static BlockPos choKet(ServerPlayer p, ServerLevel w, BlockPos tam) { // chỉ lấy khối mắt nhìn tới được: khói nằm trong lòng máy kín thì không ai sửa nổi
		for (BlockPos q : BlockPos.withinManhattan(tam, 6)) if (!w.getBlockState(q).isAir() && w.getBlockState(q).getFluidState().isEmpty() && w.getBlockState(q.above()).isAir()
			&& w.clip(new ClipContext(p.getEyePosition(), Vec3.atCenterOf(q), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p)).getBlockPos().equals(q)) return q.immutable();
		return null; }
	private void tha(ServerPlayer p, ServerLevel w, String kh, int con) {
		for (int i = 0; i < con; i++) {
			BlockPos o = p.blockPosition().offset(p.getRandom().nextInt(7) - 3, 0, p.getRandom().nextInt(7) - 3);
			Mob m = EntityTypes.ENDERMITE.create(w, EntitySpawnReason.EVENT);
			if (m == null) return; if (!w.getBlockState(o).isAir()) o = p.blockPosition();
			m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0); m.addTag("dq2.giu.chuot"); m.setCustomName(Chu.hien("Chuột quái", ChatFormatting.GRAY));
			if (w.addFreshEntity(m)) CHUOT.put(m.getUUID(), kh);
		} k.nhanh(p, "Chuột quái chui vào máy! Diệt chúng đi.", ChatFormatting.GOLD);
	}
	private boolean sua(ServerPlayer p, BlockPos q) {
		if (!Guc.dangGuc(p)) for (var e : may().entrySet()) {
			JsonObject o = e.getValue().getAsJsonObject();
			if (!e.getKey().startsWith(chieu(p) + "|") || !chu(o).equals("ket") || !sat(q, so(o, "x"), so(o, "y"), so(o, "z")) || !CcNangCapMayBangLoi.conMay(e.getKey(), MayApi::hopMay)) continue;
			if (!k.hoi(p, "bam", 10)) return true; o.addProperty("bam", so(o, "bam") + 1); k.ghi();
			if (so(o, "bam") >= k.nguyen("sua", 3)) xong(p, o);
			else k.nhanh(p, "Đang sửa: " + so(o, "bam") + "/" + k.nguyen("sua", 3), ChatFormatting.YELLOW);
			return true;
		}
		return false; }
	private void xong(ServerPlayer p, JsonObject o) {
		o.addProperty("loai", ""); o.addProperty("chay", 0); o.addProperty("lan", so(o, "lan") + 1); HoSo.congSo(p, k.khoa("sua"), 1); Chu.chat(p, "Máy đã êm trở lại.", ChatFormatting.GREEN);
		if (Guc.dangGuc(p)) return; if (k.tranGio(p, "qua", 1, k.nguyen("tran_gio", 3)) == 0) { Chu.chat(p, "Giờ chơi này bạn đã nhận đủ quà sửa máy.", ChatFormatting.GRAY); return; }
		long truot = HoSo.docSo(p, k.khoa("truot")); boolean quy = Mon2.trung(p.getRandom().nextDouble(), k.so("ti_le_quy", 0.15), truot, k.nguyen("chac_quy", 5)); HoSo.ghiSo(p, k.khoa("truot"), quy ? 0 : truot + 1);
		k.qua(p, quy ? "minecraft:diamond" : "minecraft:emerald", quy ? 1 : k.nguyen("so_thuong", 2));
	}
	private JsonObject may() { if (!k.soTheGioi().has("may")) k.soTheGioi().add("may", new JsonObject()); return k.soTheGioi().getAsJsonObject("may"); }
	private static String chu(JsonObject o) { return o.get("loai").getAsString(); } private static int so(JsonObject o, String ten) { return o.get(ten).getAsInt(); }
	private static String chieu(ServerPlayer p) { return p.level().dimension().identifier().toString(); }
	static String suCo(int lan, boolean hoaBinh) { return hoaBinh || lan % 2 == 0 ? "ket" : "chuot"; } // hoà bình chỉ có kẹt
	static boolean sat(BlockPos q, int x, int y, int z) { return Math.abs(q.getX() - x) <= 1 && Math.abs(q.getY() - y) <= 1 && Math.abs(q.getZ() - z) <= 1; }
}
