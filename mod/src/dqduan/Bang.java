package dqduan;

import dqchung.CongTac;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** Bảng ở căn cứ: chữ nổi (text_display, mất thì dựng lại), chuột phải mở màn Bảng Dự Án. */
final class Bang {
	private static final String THE = "dqduan.";
	/** Chữ đang treo trên mỗi chỗ ("bang", "thung"). */
	private static final Map<String, String> DA_VE = new HashMap<>();
	private static final List<Entity> BO = new ArrayList<>();
	private static boolean canVe = true;

	private Bang() {}

	static void quen() {
		DA_VE.clear();
		BO.clear();
		canVe = true;
	}

	static void doiChu() {
		canVe = true;
	}

	/** Chỗ này có đúng là điểm đã đặt và khối vẫn là khối lúc đặt không. */
	static boolean laDiem(So.@Nullable Diem d, Level w, BlockPos pos) {
		return d != null && d.x == pos.getX() && d.y == pos.getY() && d.z == pos.getZ() && So.chieu(w).equals(d.chieu)
			&& BuiltInRegistries.BLOCK.getKey(w.getBlockState(pos).getBlock()).toString().equals(d.khoi);
	}

	static InteractionResult chamKhoi(Player ai, Level w, InteractionHand tay, BlockHitResult cham) {
		if (!(ai instanceof ServerPlayer p) || p.isSpectator() || !CongTac.bat("g2")) return InteractionResult.PASS;
		BlockPos pos = cham.getBlockPos();
		boolean thung = Gop.laThung(w, pos);
		if (!thung && !laDiem(So.d.diaDiem.bang, w, pos)) return InteractionResult.PASS;
		if (tay == InteractionHand.MAIN_HAND) {
			if (thung) Gop.dung(p);
			else ManHinh.mo(p, "bang");
		}
		p.containerMenu.sendAllDataToRemote(); // máy người chơi có thể đã đoán là mình đặt khối xuống (số trên tay hụt 1)
		return InteractionResult.SUCCESS;
	}

	// ---------- Chữ nổi ----------
	static void tick(MinecraftServer s) {
		if (!BO.isEmpty()) {
			BO.forEach(Entity::discard);
			BO.clear();
		}
		if (!canVe && s.getTickCount() % 100 != 0) return;
		canVe = false;
		ve(s, "bang", So.d.diaDiem.bang, 1.5, chuBang());
		ve(s, "thung", So.d.diaDiem.thung, 1.3, chuThung());
	}

	private static void ve(MinecraftServer s, String loai, So.@Nullable Diem d, double cao, Component chu) {
		if (d == null) return;
		ServerLevel w = s.getLevel(So.chieu(d.chieu));
		BlockPos pos = new BlockPos(d.x, d.y, d.z);
		// chưa nạp xong thực thể mà dựng thì thành hai bảng chồng nhau
		if (w == null || !w.areEntitiesLoaded(ChunkPos.pack(pos)) || !w.isPositionEntityTicking(pos)) return;
		List<? extends Entity> cu = w.getEntities(EntityTypes.TEXT_DISPLAY, new AABB(pos).inflate(2, 4, 2), e -> e.entityTags().contains(THE + loai));
		if (!CongTac.bat("g2")) {
			cu.forEach(Entity::discard);
			return;
		}
		String moi = chu.getString();
		if (cu.size() == 1 && moi.equals(DA_VE.get(loai))) return;
		cu.forEach(Entity::discard);
		CompoundTag t = new CompoundTag();
		t.put("text", ComponentSerialization.CODEC.encodeStart(w.registryAccess().createSerializationContext(NbtOps.INSTANCE), chu).getOrThrow());
		t.putString("billboard", "vertical");
		t.putInt("line_width", 300);
		CompoundTag co = new CompoundTag(); // chữ cỡ gốc che kín màn hình khi đứng cạnh thùng
		co.put("left_rotation", so(0, 0, 0, 1));
		co.put("right_rotation", so(0, 0, 0, 1));
		co.put("translation", so(0, 0, 0));
		co.put("scale", so(0.5f, 0.5f, 0.5f));
		t.put("transformation", co);
		Entity e = EntityType.loadEntityRecursive(EntityTypes.TEXT_DISPLAY, t, w, EntitySpawnReason.COMMAND, x -> x);
		if (e == null) return;
		e.snapTo(d.x + 0.5, d.y + cao, d.z + 0.5, 0, 0);
		e.addTag(THE + loai);
		w.addFreshEntity(e);
		DA_VE.put(loai, moi);
	}

	private static net.minecraft.nbt.ListTag so(float... v) {
		net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
		for (float f : v) l.add(net.minecraft.nbt.FloatTag.valueOf(f));
		return l;
	}

	/** Chữ nổi còn sót ở chỗ cũ (đã dời bảng): bỏ khi nó được nạp lại. */
	static void khiNap(Entity e, ServerLevel w) {
		if (e.getType() != EntityTypes.TEXT_DISPLAY) return;
		for (String loai : new String[] {"bang", "thung"}) {
			if (!e.entityTags().contains(THE + loai)) continue;
			So.Diem d = loai.equals("bang") ? So.d.diaDiem.bang : So.d.diaDiem.thung;
			if (d == null || !So.chieu(w).equals(d.chieu) || Math.abs(e.getX() - d.x - 0.5) > 0.1 || Math.abs(e.getZ() - d.z - 0.5) > 0.1) BO.add(e);
		}
	}

	/** Gỡ chữ nổi đang nạp ở một chỗ (trước khi dời bảng hay thùng đi chỗ khác). */
	static void go(MinecraftServer s, So.@Nullable Diem d, String loai) {
		if (d == null) return;
		ServerLevel w = s.getLevel(So.chieu(d.chieu));
		if (w == null) return;
		w.getEntities(EntityTypes.TEXT_DISPLAY, new AABB(new BlockPos(d.x, d.y, d.z)).inflate(2, 4, 2), e -> e.entityTags().contains(THE + loai)).forEach(Entity::discard);
		DA_VE.remove(loai);
	}

	private static String thanhChu(int co, int muc) {
		int o = Math.clamp(muc <= 0 ? 10 : Math.round(10f * co / muc), 0, 10);
		return "■".repeat(o) + "□".repeat(10 - o) + " " + Math.min(co, muc) + "/" + muc;
	}

	private static List<String> nguoiGop() {
		return So.d.gopNguoi.keySet().stream().map(So::ten).sorted().toList();
	}

	private static Component chuBang() {
		int[][] t = So.thanh();
		MutableComponent c = Component.literal("BẢNG DỰ ÁN · " + So.tenChuong() + "\n").withStyle(ChatFormatting.GOLD);
		c.append(Component.literal("Góp đồ " + thanhChu(t[0][0], t[0][1]) + "\nTìm công trình " + thanhChu(t[1][0], t[1][1])
			+ "\nChiến tích " + thanhChu(t[2][0], t[2][1]) + "\nXây " + thanhChu(t[3][0], t[3][1]) + "\n").withStyle(ChatFormatting.WHITE));
		c.append(Component.literal("Đầy 3 thanh: " + So.thuong(So.d.chuong)).withStyle(ChatFormatting.GREEN));
		if (!So.d.gopNguoi.isEmpty()) c.append(Component.literal("\nNgười góp: " + String.join(", ", nguoiGop())).withStyle(ChatFormatting.AQUA));
		return c.append(Component.literal("\nBấm chuột phải để xem").withStyle(ChatFormatting.GRAY));
	}

	private static Component chuThung() {
		return Component.literal("THÙNG GÓP\n").withStyle(ChatFormatting.GOLD)
			.append(Component.literal("Đá · Gỗ khúc · Cát, kính\nKhối slime, ngọc, xương\nCầm đồ rồi bấm chuột phải\n").withStyle(ChatFormatting.WHITE))
			.append(Component.literal(Gop.KHONG_LAY_LAI).withStyle(ChatFormatting.RED));
	}

	// ---------- Màn Bảng Dự Án ----------
	static void dangKy() {
		ManHinh.dangKy("bang", (p, nut) -> {
			if (nut.equals("viec")) Viec.veLai(p);
			else if (nut.equals("khanhthanh")) Xay.lenh(p, new String[0]);
			else if (nut.startsWith("ghe:")) {
				Xay.ghe(p, new String[] {nut.substring(4)});
				ManHinh.mo(p, "bang");
			}
		}, Bang::man);
	}

	private static Khoi thanhMan(String ten, int co, int muc, String mon) {
		return Khoi.thanh(ten + " " + Math.min(co, muc) + "/" + muc, muc <= 0 ? 1 : (double) co / muc).mau(co >= muc ? "green" : "yellow").mon(mon);
	}

	static Man man(ServerPlayer p) {
		if (!CongTac.bat("g2")) return new Man("bang", "Bảng Dự Án").them(Khoi.dong("Bảng Dự Án đang tắt.")).nut("viec", "Quay về");
		int[][] t = So.thanh();
		Man m = new Man("bang", "Bảng Dự Án · " + So.tenChuong());
		m.them(thanhMan("Góp đồ", t[0][0], t[0][1], "minecraft:chest"));
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < So.LOAI.length; i++) b.append(i == 0 ? "" : " · ").append(So.TEN_LOAI[i]).append(' ').append(So.d.gop.getOrDefault(So.LOAI[i], 0));
		m.them(Khoi.dong(b + ". Mỗi loại nhiều nhất " + So.mucGop() / 2 + ". Khối slime, ngọc, xương tính 9."));
		m.them(Tim.BANG.isEmpty() ? Khoi.dong("Thanh Tìm đang tắt.") : thanhMan("Tìm công trình", t[1][0], t[1][1], "minecraft:compass"));
		m.them(thanhMan("Chiến tích", t[2][0], t[2][1], "minecraft:iron_sword"));
		m.them(thanhMan("Xây", t[3][0], t[3][1], "minecraft:bricks"));
		m.them(Khoi.the("Đầy 3 thanh: " + So.thuong(So.d.chuong) + ".").mau("gold"));
		if (So.coTran()) m.them(Khoi.dong("7 ngày thật đầu chương: mỗi người lấp nhiều nhất nửa thanh Góp và nửa thanh Tìm."));
		m.them(Khoi.dong(So.d.gopNguoi.isEmpty() ? "Chưa ai góp đồ." : "Đã góp: " + String.join(", ", nguoiGop())));
		for (So.Xay x : So.d.xay) {
			if (x.xong) continue;
			boolean duoc = !x.chu.equals(p.getUUID().toString()) && !x.ghe.contains(p.getUUID().toString()) && Xay.dungCho(p, x);
			m.them(Khoi.the("Chờ ghé xem: «" + x.ten + "» của " + So.ten(x.chu) + " ở " + (x.hop[0] + x.hop[3]) / 2 + ", " + (x.hop[2] + x.hop[5]) / 2)
				.nut(new Nut("ghe:" + x.id, "Đã ghé xem", !duoc)));
		}
		So.d.xay.stream().filter(x -> x.xong).toList().reversed().stream().limit(5)
			.forEach(x -> m.them(Khoi.muc("Công trình #" + x.id + " «" + x.ten + "» của " + So.ten(x.chu))));
		So.d.kyQuanXong.forEach(k -> m.them(Khoi.muc("Kỳ Quan đã xong: «" + k + "»")));
		if (So.d.chuong > 3) m.them(Khoi.dong("Đặt tên Kỳ Quan: gõ /dq tenkyquan <tên>."));
		Viec.dongNang(m);
		return m.nut("khanhthanh", "Khánh thành").nut("viec", "Quay về");
	}
}
