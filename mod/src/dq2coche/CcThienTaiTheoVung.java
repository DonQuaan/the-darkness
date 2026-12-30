package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Vung;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Thiên tai theo vùng (CC-099): lâu lâu vùng quanh một người chịu địa chấn hay mưa tro, không sửa khối; ở lại đánh quái tai ương được Than Hồn. */
public final class CcThienTaiTheoVung implements CoChe {
	private static final String THE = "dq2.cc.taiuong";

	private static final class Tai {
		ServerLevel w; BlockPos tam; String vung, kieu; int batDau, buoc;
		final UUID tran = UUID.randomUUID();
		final List<Mob> quai = new ArrayList<>();
	}
	private Tai tai;
	private int doi;

	@Override
	public void mo(KhungCoChe k) {
		int cach = k.nguyen("cach_tick", 48000), bao = k.nguyen("bao_truoc_tick", 600), dai = k.nguyen("dai_tick", 2400);
		int banKinh = k.nguyen("ban_kinh", 48), moiMon = k.nguyen("moi_mon", 3), tran = k.nguyen("tran_gio", 4), toiDa = k.nguyen("quai_toi_da", 6);
		String soHa = Mon2.khoa(k.khoa("ha"));
		k.moiNhip(20, s -> {
			if (tai != null) nhip(bao, dai, banKinh, toiDa);
			else if (!s.getPlayerList().getPlayers().isEmpty() && (doi += 20) >= cach) doi = moDau(s, bao, banKinh) ? 0 : cach - 600;
		});
		k.haQuai((p, e, nguon) -> {
			if (tai != null && e.entityTags().contains(THE)) TroThienTai.thuong(k, p, soHa, moiMon, tran);
		});
		k.dongServer(() -> { tai = null; doi = 0; });
		Nhip2.moi(100, s -> { if (tai != null && !k.bat()) huy(); }); // tắt công tắc giữa chừng thì dọn nạn và quái
		k.trang("minecraft:magma_block", (p, man) -> {
			if (tai == null) man.them(Khoi.dong("Trời đất đang yên. Trước khi một vùng gặp nạn, chat sẽ báo sớm " + bao / 20 + " giây.").mau("green"));
			else {
				man.them(Khoi.dong(TroThienTai.ten(tai.kieu) + " ở " + Vung.ten(tai.vung) + (p.level() == tai.w ? ", cách bạn " + (int) Math.sqrt(p.blockPosition().distSqr(tai.tam)) + " khối." : ", ở thế giới khác.")).mau("gold"));
				man.them(Khoi.thanh("Còn lại", (bao + dai - (Nhip2.tick() - tai.batDau)) / (double) (bao + dai)));
			}
			man.them(Khoi.muc("Địa chấn: nghe báo rung thì giữ Shift, nếu không sẽ bị hất lên và chậm lại."));
			man.them(Khoi.muc("Mưa tro: đội mũ hoặc đứng dưới mái, nếu không đòn đánh yếu đi."));
			man.them(Khoi.dong("Bạn đã hạ " + HoSo.docSo(p, soHa) + " quái tai ương. Cứ " + moiMon + " con được một Than Hồn, tối đa " + tran + " mỗi giờ chơi.").mau("gray"));
		}, (p, nut) -> {});
	}

	private boolean moDau(MinecraftServer s, int bao, int banKinh) {
		List<ServerPlayer> ds = s.getPlayerList().getPlayers().stream().filter(p -> p.isAlive() && !p.isSpectator()
			&& !p.level().dimension().identifier().toString().equals("thapdem:san") && p.level().getDifficulty() != Difficulty.PEACEFUL
			&& !CcKheNutBongToi.coTran.test(p.level(), p.blockPosition())).toList(); // người đang đánh boss hay raid không bị chọn làm tâm tai ương
		if (ds.isEmpty()) return false;
		var r = s.overworld().getRandom();
		ServerPlayer chon = ds.get(r.nextInt(ds.size()));
		Tai t = new Tai();
		t.w = chon.level();
		t.tam = chon.blockPosition();
		t.vung = Vung.cua(t.w, t.tam);
		t.kieu = TroThienTai.kieuCua(t.vung, r.nextBoolean());
		t.batDau = Nhip2.tick();
		tai = t;
		for (ServerPlayer p : trongVung(banKinh)) {
			Chu.chat(p, TroThienTai.ten(t.kieu) + " sắp ập xuống " + Vung.ten(t.vung) + " sau " + bao / 20 + " giây. " + TroThienTai.cachTranh(t.kieu) + " Ở lại hạ quái tai ương để lấy Than Hồn, hoặc rời đi, không mất gì.", ChatFormatting.GOLD);
			t.w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 1f, 0.5f);
		}
		return true;
	}

	private List<ServerPlayer> trongVung(int banKinh) {
		return tai.w.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && p.blockPosition().closerThan(tai.tam, banKinh)).toList();
	}

	private void nhip(int bao, int dai, int banKinh, int toiDa) {
		Tai t = tai;
		int troi = Nhip2.tick() - t.batDau;
		if (troi >= bao + dai) {
			for (ServerPlayer p : trongVung(banKinh)) Chu.chat(p, TroThienTai.ten(t.kieu) + " đã qua.", ChatFormatting.GREEN);
			huy();
			return;
		}
		List<ServerPlayer> o = trongVung(banKinh);
		if (troi < bao || o.isEmpty()) return;
		t.buoc++;
		boolean rung = t.kieu.equals("dia_chan");
		// Người đang trong trận boss hay raid thì tai ương bỏ qua: không hất, không làm yếu đòn, không thả quái cạnh họ.
		o = o.stream().filter(p -> !CcKheNutBongToi.coTran.test(t.w, p.blockPosition())).toList();
		if (o.isEmpty()) return;
		for (ServerPlayer p : o) if (!Guc.dangGuc(p)) { if (rung) TroThienTai.diaChan(p, TroThienTai.pha(t.buoc)); else TroThienTai.muaTro(p, t.buoc); }
		t.quai.removeIf(m -> m.isRemoved() || !m.isAlive());
		if (t.buoc % 8 == 1) for (int i = 0; i < 2 && t.quai.size() < toiDa; i++)
			TroThaQuai.tha(t.w, rung ? EntityTypes.SPIDER : EntityTypes.HUSK, o.get(t.w.getRandom().nextInt(o.size())).blockPosition(), 10, 5, THE, "Quái Tai Ương", t.tran, t.quai);
	}

	private void huy() {
		for (Mob m : tai.quai) if (tai.w.getEntity(m.getUUID()) instanceof Mob x) x.discard();
		tai = null;
		doi = 0;
	}
}

/** Tác động lên người chơi và phần tính thuần của thiên tai. */
final class TroThienTai {
	private TroThienTai() {}

	/** Đếm số quái tai ương đã hạ từ trước tới nay; cứ moiMon con một Than Hồn, có trần mỗi giờ chơi. */
	static void thuong(KhungCoChe k, ServerPlayer p, String soHa, int moiMon, int tran) {
		long n = HoSo.congSo(p, soHa, 1);
		if (!duocMon(n, moiMon)) k.nhanh(p, "Quái tai ương đã hạ: " + n, ChatFormatting.GOLD);
		else if (k.tranGio(p, "than_hon", 1, tran) == 0) Chu.chat(p, "Giờ chơi này bạn đã đủ phần Than Hồn từ thiên tai.", ChatFormatting.GRAY);
		else if (NguyenLieu.roi(p, "than_hon", 1) > 0) Chu.chat(p, "Bạn moi được Than Hồn từ quái tai ương.", ChatFormatting.AQUA);
	}

	static void diaChan(ServerPlayer p, int pha) {
		if (pha == 1) Chu.nhanh(p, "Đất sắp rung: giữ Shift để trụ vững!", ChatFormatting.RED);
		if (pha == 0) return;
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PORTAL_AMBIENT, SoundSource.AMBIENT, pha == 2 ? 1f : 0.4f, 0.4f);
		p.level().sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY(), p.getZ(), pha == 2 ? 30 : 8, 2, 0.1, 2, 0.02);
		if (pha != 2 || p.isShiftKeyDown()) return;
		p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
		if (p.connection != null && p.onGround()) p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), new Vec3(p.getDeltaMovement().x, 0.35, p.getDeltaMovement().z)));
	}

	static void muaTro(ServerPlayer p, int buoc) {
		p.level().sendParticles(ParticleTypes.ASH, p.getX(), p.getY() + 4, p.getZ(), 80, 8, 3, 8, 0);
		if (buoc % 6 == 0 && p.level().canSeeSky(p.blockPosition()) && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
			p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 0));
			Chu.nhanh(p, "Tro vào mắt: đội mũ hoặc vào dưới mái.", ChatFormatting.GRAY);
		}
	}

	// ---------- Phần thuần ----------
	/** Trong lòng đất và Hoả Ngục không có trời để mưa tro nên chỉ địa chấn. */
	static String kieuCua(String vung, boolean rut) { return vung.equals("long_dat") || vung.equals("nether") || rut ? "dia_chan" : "mua_tro"; }

	/** Chu kỳ 6 nhịp (6 giây): nhịp 1 báo trước, nhịp 3 rung thật, còn lại yên. */
	static int pha(int buoc) { return buoc % 6 == 1 ? 1 : buoc % 6 == 3 ? 2 : 0; }

	static boolean duocMon(long ha, int moiMon) { return ha > 0 && ha % Math.max(1, moiMon) == 0; }

	static String cachTranh(String kieu) { return kieu.equals("dia_chan") ? "Khi được báo rung thì giữ Shift." : "Đội mũ hoặc đứng dưới mái."; }

	static String ten(String kieu) { return kieu.equals("dia_chan") ? "Địa chấn" : "Mưa tro"; }
}
