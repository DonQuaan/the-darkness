package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/** Phòng kho niêm phong: rương chưa ai mở còn giấu một kho sau lớp niêm. Phá niêm thì quái tỉnh, đồ trào ra, hết giờ cửa sập: nhặt kịp món nào là của mình. */
public final class CcPhongKhoNiemPhong implements CoChe {
	private final Map<UUID, LuotKho> dang = new HashMap<>();

	@Override
	public void mo(KhungCoChe k) {
		int giay = k.nguyen("giay", 25), xa = k.nguyen("roi_xa", 12), tran = k.nguyen("tran_gio", 2), quai = k.nguyen("quai", 3), chac = k.nguyen("chac_hiem", 4);
		k.dungKhoi((p, tay, o) -> {
			BlockPos cho = o.getBlockPos().immutable();
			if (tay != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || Guc.dangGuc(p) || dang.containsKey(p.getUUID())
				|| !(p.level().getBlockEntity(cho) instanceof RandomizableContainerBlockEntity r) || r instanceof DispenserBlockEntity || r.getLootTable() == null) return InteractionResult.PASS;
			String dau = p.level().dimension().identifier().getPath() + "/" + cho.asLong();
			JsonArray da = k.soTheGioi().has("da") ? k.soTheGioi().getAsJsonArray("da") : new JsonArray();
			if (da.contains(new JsonPrimitive(dau))) return InteractionResult.PASS;
			// hỏi lại: lần bấm thứ hai phải cách lần đầu ít nhất nửa giây, trong vòng năm giây
			if (k.hoi(p, "xn" + dau, 100) || k.conHoi(p, "xn" + dau) > 90) {
				Chu.nhanh(p, "Dưới rương còn một kho niêm phong. Cúi bấm lần nữa để phá niêm: quái sẽ tỉnh.", ChatFormatting.GOLD);
				return InteractionResult.SUCCESS;
			}
			if (k.tranGio(p, "kho", 1, tran) == 0) {
				Chu.nhanh(p, "Giờ chơi này đã phá đủ kho, rương mở như thường.", ChatFormatting.YELLOW);
				return InteractionResult.PASS;
			}
			da.add(dau);
			BlockState khoi = p.level().getBlockState(cho); // rương đôi là một rương: khoá luôn nửa kia
			if (khoi.getBlock() instanceof ChestBlock && khoi.getValue(ChestBlock.TYPE) != ChestType.SINGLE) da.add(p.level().dimension().identifier().getPath() + "/" + ChestBlock.getConnectedBlockPos(cho, khoi).asLong());
			while (da.size() > 500) da.remove(0);
			k.soTheGioi().add("da", da);
			k.ghi();
			LuotKho l = new LuotKho(p.level(), cho, Nhip2.tick(), giay, Mon2.trung(1, 0, HoSo.docSo(p, k.khoa("trat")), chac));
			dang.put(p.getUUID(), l);
			tieng(l, SoundEvents.BELL_BLOCK, 0.7f);
			l.goiQuai(p, quai);
			Chu.chat(p, "Niêm phong vỡ! Cửa kho mở " + giay + " giây, nhặt được gì là của bạn. Đi xa quá " + xa + " khối hay gục thì cửa sập sớm.", ChatFormatting.GOLD);
			return InteractionResult.SUCCESS;
		});
		k.moiNhip(20, s -> {
			for (UUID id : List.copyOf(dang.keySet())) {
				LuotKho l = dang.get(id);
				ServerPlayer p = s.getPlayerList().getPlayer(id);
				if (p == null || LuatPhongKho.sapDong(p.isAlive() && !Guc.dangGuc(p), p.level() == l.w, Math.sqrt(p.blockPosition().distSqr(l.ruong)), xa, Nhip2.tick(), l.het)) {
					dong(k, id, p);
					continue;
				}
				l.tha(p);
				if (l.giua > 0 && Nhip2.tick() >= l.giua) {
					l.giua = 0;
					tieng(l, SoundEvents.BELL_BLOCK, 0.9f);
					Chu.chat(p, "Chuông lại đổ: đợt quái thứ hai tỉnh dậy!", ChatFormatting.RED);
					l.goiQuai(p, quai);
				}
				int con = (l.het - Nhip2.tick() + 19) / 20;
				k.nhanh(p, "Cửa kho sập sau " + con + " giây", ChatFormatting.RED);
				if (con <= 5) tieng(l, SoundEvents.NOTE_BLOCK_HAT.value(), 1.5f);
			}
		});
		k.ra(p -> dong(k, p.getUUID(), p));
		k.chet(p -> dong(k, p.getUUID(), p));
		Nhip2.moi(20, s -> { if (!k.bat()) dongHet(k, s); }); // tắt công tắc giữa chừng thì sập cửa, dọn đồ đã thả
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> dongHet(k, s));
		k.dongServer(dang::clear);
		k.trang("minecraft:chest", (p, man) -> man.them(Khoi.dong("Gặp rương chưa ai mở: cúi, tay không, bấm hai lần vào rương để phá niêm phong."))
			.them(Khoi.muc("Đồ trào ra trong " + giay + " giây. Hết giờ, đi xa hay gục thì món chưa nhặt mất theo cửa. Rương gốc vẫn còn nguyên."))
			.them(Khoi.muc("Quái tỉnh hai đợt. Tối đa " + tran + " kho mỗi giờ chơi, cứ " + chac + " kho thì chắc chắn có ít nhất một món hiếm.")), (p, nut) -> {});
	}

	private void dongHet(KhungCoChe k, MinecraftServer s) {
		for (UUID id : List.copyOf(dang.keySet())) dong(k, id, s.getPlayerList().getPlayer(id));
	}

	private void dong(KhungCoChe k, UUID id, ServerPlayer p) {
		LuotKho l = dang.remove(id);
		if (l == null) return;
		// đếm theo món: các chồng cùng loại tự gộp trên sàn nên đếm theo chồng sẽ sai
		int sot = l.roi.stream().filter(e -> !e.isRemoved()).mapToInt(e -> e.getItem().getCount()).sum();
		l.roi.forEach(ItemEntity::discard);
		tieng(l, SoundEvents.IRON_DOOR_CLOSE, 0.6f);
		if (p == null) return;
		HoSo.ghiSo(p, k.khoa("trat"), l.coHiem ? 0 : HoSo.docSo(p, k.khoa("trat")) + 1);
		Chu.chat(p, "Cửa kho sập! Bạn mang được " + (l.soMon - sot) + " món đồ, " + sot + " món nằm lại trong kho.", ChatFormatting.GOLD);
	}

	private static void tieng(LuotKho l, SoundEvent t, float cao) {
		l.w.playSound(null, l.ruong, t, SoundSource.BLOCKS, 1.2f, cao);
	}
}

/** Một lượt mở kho đang chạy: giờ đóng, đồ đã thả, quái đã gọi. */
final class LuotKho {
	final UUID ma = UUID.randomUUID();
	final List<ItemEntity> roi = new ArrayList<>();
	final ServerLevel w;
	final BlockPos ruong;
	final int het;
	final boolean phaiHiem;
	int giua, soMon;
	boolean coHiem;

	LuotKho(ServerLevel w, BlockPos ruong, int nay, int giay, boolean phaiHiem) {
		this.w = w;
		this.ruong = ruong;
		this.phaiHiem = phaiHiem;
		het = nay + giay * 20;
		giua = nay + giay * 10;
	}

	/** Trào thêm một chồng đồ từ rương ra, chỉ dành cho người phá niêm. */
	void tha(ServerPlayer p) {
		var r = w.getRandom();
		LuatPhongKho.Hang h = LuatPhongKho.HANG[phaiHiem && !coHiem ? LuatPhongKho.HANG.length - 2 : LuatPhongKho.chon(LuatPhongKho.HANG, r.nextDouble())];
		coHiem |= h.hiem();
		ItemStack mon = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(h.id())), 1 + r.nextInt(h.toiDa()));
		ItemEntity e = new ItemEntity(w, ruong.getX() + 0.5, ruong.getY() + 1.2, ruong.getZ() + 0.5, mon, (r.nextDouble() - 0.5) * 0.45, 0.25, (r.nextDouble() - 0.5) * 0.45);
		e.setTarget(p.getUUID()); // chỉ người phá niêm nhặt được, và không gộp với đồ người khác đánh rơi
		e.setPickUpDelay(10);
		int so = mon.getCount();
		if (w.addFreshEntity(e) && roi.add(e)) soMon += so;
	}

	/** Quái dữ của vùng tỉnh quanh rương; không gọi được loài 2.0 thì là xác sống thường. Tính vào suất quái của lượt. */
	void goiQuai(ServerPlayer p, int so) {
		List<String> loai = LuatPhongKho.loaiGac(Kho2.tatCa("quai"), Vung.cua(w, ruong));
		var r = w.getRandom();
		for (int i = 0, thu = 0; i < so && thu < 40; thu++) {
			BlockPos o = ruong.offset(r.nextInt(11) - 5, r.nextInt(4) - 1, r.nextInt(11) - 5);
			if (!w.getBlockState(o).isAir() || !w.getBlockState(o.above()).isAir() || w.getBlockState(o.below()).isAir()) continue;
			i++;
			var m = loai.isEmpty() ? null : Noi.quai.goi(loai.get(r.nextInt(loai.size())), w, net.minecraft.world.phys.Vec3.atBottomCenterOf(o), ma);
			if (m == null && SuatQuai.con(ma) > 0 && (m = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(w, net.minecraft.world.entity.EntitySpawnReason.EVENT)) != null) {
				m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, r.nextFloat() * 360, 0);
				m.finalizeSpawn(w, w.getCurrentDifficultyAt(o), net.minecraft.world.entity.EntitySpawnReason.EVENT, null);
				if (w.addFreshEntity(m)) SuatQuai.nhan(ma, m);
			}
			if (m != null) m.setTarget(p);
		}
	}
}

/** Bảng đồ trong kho và các phép tính, thử được ngoài game. */
final class LuatPhongKho {
	record Hang(String id, int toiDa, int trong, boolean hiem) {}

	/** Hai dòng cuối là đồ hiếm; dòng áp chót dùng khi phải cho chắc một món hiếm. */
	static final Hang[] HANG = {new Hang("iron_ingot", 3, 24, false), new Hang("gold_ingot", 2, 14, false), new Hang("coal", 6, 18, false), new Hang("arrow", 8, 14, false),
		new Hang("bread", 3, 12, false), new Hang("lapis_lazuli", 5, 8, false), new Hang("emerald", 2, 6, false), new Hang("diamond", 1, 3, true), new Hang("golden_apple", 1, 1, true)};

	/** Chọn theo trọng số, rut trong [0; 1). */
	static int chon(Hang[] ds, double rut) {
		double con = rut * Arrays.stream(ds).mapToInt(Hang::trong).sum();
		for (int i = 0; i < ds.length; i++) if ((con -= ds[i].trong()) < 0) return i;
		return ds.length - 1;
	}

	/** Loài được canh kho: thù địch của vùng. Bỏ thân creeper vì nó nổ tung cả rương gốc lẫn đồ vừa trào ra. */
	static List<String> loaiGac(Map<String, JsonObject> tat, String vung) {
		return tat.entrySet().stream().filter(e -> !Json2.co(e.getValue(), "nhap", false) && Json2.chu(e.getValue(), "vung", "").equals(vung)
			&& Json2.chu(e.getValue(), "loai", "").equals("thu_dich") && !Json2.chu(e.getValue(), "than", "").equals("creeper")).map(Map.Entry::getKey).toList();
	}

	static boolean sapDong(boolean song, boolean cungChieu, double cach, int xa, int nay, int het) {
		return !song || !cungChieu || cach > xa || nay >= het;
	}
}
