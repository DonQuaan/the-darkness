package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Nhip2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.LenhChoi;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Trao tế lực: đồng đội gục quá một lần thì bạn cho mượn một phần máu tối đa trong chốc lát để họ đứng dậy khoẻ hơn. */
public final class CcTraoTeLuc implements CoChe {
	/** Lần gục thứ mấy: quá quenSau tick không gục thì đếm lại từ đầu. */
	static int lanGuc(int daDem, int lucTruoc, int nay, int quenSau) {
		return daDem > 0 && nay - lucTruoc <= quenSau ? daDem + 1 : 1;
	}

	/** Còn đỡ kịp: đang gục, hoặc vừa đứng dậy chưa quá han tick. */
	static boolean conKip(boolean dangGuc, int tuLucDay, int han) {
		return dangGuc || tuLucDay <= han;
	}

	/** Lý do không trao được, rỗng là trao được. tuLucDay: số tick từ lúc đứng dậy. */
	static String chan(int lan, int lanTu, boolean dangGuc, int tuLucDay, int han, boolean daNhan, double mauNguoiTrao, double mau, double conItNhat) {
		if (lan < lanTu) return "Người ấy chưa gục quá một lần.";
		if (!conKip(dangGuc, tuLucDay, han)) return "Người ấy đã đứng vững lại rồi.";
		if (daNhan) return "Lần gục này đã có người trao tế lực.";
		return mauNguoiTrao - mau < conItNhat ? "Máu tối đa của bạn còn thấp, chưa trao được." : "";
	}

	@Override
	public void mo(KhungCoChe k) {
		TeLuc t = new TeLuc();
		k.dongServer(() -> { t.nga.clear(); t.cho.xoaHet(); t.nhan.xoaHet(); });
		LenhChoi.dang("hienmau", (p, a) -> { if (a.length == 1) t.trao(k, p, p.level().getServer().getPlayerList().getPlayerByName(a[0])); else k.moTrang(p); }, k::bat);
		k.moiNguoi(10, p -> {
			TeLuc.Nga n = t.nga.get(p.getUUID());
			boolean guc = Guc.dangGuc(p);
			if (n == null && !guc) return;
			if (n == null) t.nga.put(p.getUUID(), n = new TeLuc.Nga());
			boolean moiGuc = guc && !n.guc, moiDay = !guc && n.guc;
			n.guc = guc;
			if (moiGuc) {
				n.lan = lanGuc(n.lan, n.luc, Nhip2.tick(), k.nguyen("quen_sau", 12000));
				n.luc = Nhip2.tick();
				n.daNhan = false;
				if (n.lan >= k.nguyen("lan_tu", 2)) TeLuc.goiBan(k, p, n.lan);
			} else if (moiDay) {
				n.day = Nhip2.tick();
				if (n.tu != null) t.dayManh(k, p, n);
			}
		});
		k.chet(p -> {
			TeLuc.Nga n = t.nga.remove(p.getUUID());
			if (n != null && n.tu != null && n.han > Nhip2.tick()) t.traLai(p, n.tu); // không cứu được thì trả máu cho người trao
			t.cho.quen(p.getUUID());
			t.nhan.quen(p.getUUID()); // người hồi sinh là thân mới, không còn bản sửa thuộc tính
		});
		k.vao(p -> { t.cho.apLai(p); t.nhan.apLai(p); }); // thoát ra vào lại không xoá được đợt tế lực còn hạn
		k.trang("minecraft:golden_apple", (p, man) -> {
			man.them(Khoi.dong("Đồng đội gục từ lần thứ " + k.nguyen("lan_tu", 2) + " thì gõ /hienmau Tên khi đứng gần. Bạn bớt " + k.nguyen("mau", 4) / 2 + " tim tối đa trong " + k.nguyen("lau", 1200) / 20 + " giây, họ đứng dậy được thêm chừng ấy tim và kháng đòn một lúc. Lần gục chỉ được đếm khi cách lần trước không quá " + k.nguyen("quen_sau", 12000) / 1200 + " phút."));
			for (ServerPlayer q : p.level().players()) {
				TeLuc.Nga n = t.nga.get(q.getUUID());
				if (q != p && n != null && n.lan >= k.nguyen("lan_tu", 2) && n.tu == null && !n.daNhan && conKip(n.guc, Nhip2.tick() - n.day, k.nguyen("han", 200))) man.them(Khoi.the(q.getScoreboardName() + " đã gục " + n.lan + " lần").mau("gold").nut("tang:" + q.getUUID(), "Trao tế lực"));
			}
			long lan = HoSo.docSo(p, k.khoa("lan"));
			int moc = Math.max(1, k.nguyen("moc", 3));
			man.them(Khoi.thanh("Bạn đã đỡ đồng đội dậy bằng tế lực " + lan + " lần, còn " + (moc - lan % moc) + " lần tới phần quà Tro Canh", (double) (lan % moc) / moc).mau("green"));
		}, (p, nut) -> {
			if (nut.startsWith("tang:")) for (ServerPlayer q : p.level().players()) if (nut.equals("tang:" + q.getUUID())) t.trao(k, p, q);
			k.moTrang(p);
		});
	}
}

/** Ai đang gục mấy lần, ai đang cho mượn máu, và việc trao tế lực. */
final class TeLuc {
	static final class Nga { boolean guc, daNhan; int lan, luc, han, day = -999999; UUID tu; }

	final Map<UUID, Nga> nga = new HashMap<>();
	final MauMuon cho = new MauMuon("cho"), nhan = new MauMuon("nhan");

	void trao(KhungCoChe k, ServerPlayer p, ServerPlayer q) {
		// nút của trang đi thẳng tới đây, không qua cửa lệnh: tự chặn người đang gục, đã chết, đang xem
		String sai = !p.isAlive() || p.isSpectator() || Guc.dangGuc(p) ? "Lúc này bạn chưa trao tế lực được."
			: q == null ? "Không thấy ai tên như vậy đang chơi."
			: q == p ? "Không tự trao tế lực cho mình được."
			: q.level() != p.level() || q.distanceTo(p) > k.so("tam", 16) ? "Phải đứng cách đồng đội không quá " + k.nguyen("tam", 16) + " khối." : "";
		if (!sai.isEmpty()) { Chu.chat(p, sai, ChatFormatting.YELLOW); return; }
		Nga n = nga.getOrDefault(q.getUUID(), new Nga());
		double mau = k.so("mau", 4);
		String chan = CcTraoTeLuc.chan(n.lan, k.nguyen("lan_tu", 2), n.guc, Nhip2.tick() - n.day, k.nguyen("han", 200), n.daNhan || n.tu != null, p.getMaxHealth(), mau, k.so("con_it_nhat", 10));
		if (chan.isEmpty() && cho.dang(p.getUUID())) chan = "Bạn đang trao tế lực cho một người rồi.";
		if (chan.isEmpty() && !k.hoi(p, "trao", k.nguyen("hoi", 6000))) chan = "Bạn cần nghỉ thêm " + k.conHoi(p, "trao") / 20 + " giây mới trao tiếp được.";
		if (!chan.isEmpty()) { Chu.chat(p, chan, ChatFormatting.YELLOW); return; }
		cho.muon(p, -mau, k.nguyen("lau", 1200));
		n.tu = p.getUUID();
		n.han = Nhip2.tick() + k.nguyen("lau", 1200); // người nhận chỉ hưởng phần còn lại của đúng khoảng người trao đang chịu
		Chu.chat(p, "Bạn đã trao tế lực cho " + q.getScoreboardName() + ".", ChatFormatting.GREEN);
		if (!n.guc) dayManh(k, q, n);
	}

	/** Người được trao chết trước khi đứng dậy: trả máu tối đa cho người trao và báo cho họ. */
	void traLai(ServerPlayer nga, UUID nguoiTrao) {
		cho.go(nga.level().getServer(), nguoiTrao);
		ServerPlayer p = nga.level().getServer().getPlayerList().getPlayer(nguoiTrao);
		if (p != null) Chu.chat(p, nga.getScoreboardName() + " không qua khỏi, máu tối đa đã trở về với bạn.", ChatFormatting.GRAY);
	}

	void dayManh(KhungCoChe k, ServerPlayer p, Nga n) {
		ServerPlayer nguoiTrao = p.level().getServer().getPlayerList().getPlayer(n.tu);
		n.tu = null;
		int con = n.han - Nhip2.tick();
		if (con <= 0) return; // người trao đã lấy lại máu thì không còn gì để nhận
		n.daNhan = true;
		double mau = k.so("mau", 4);
		nhan.muon(p, mau, con);
		p.heal((float) mau);
		p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, k.nguyen("khang", 200), 0));
		Chu.chat(p, "Tế lực đã tới: thêm " + (int) mau / 2 + " tim tối đa trong " + con / 20 + " giây và kháng đòn một lúc.", ChatFormatting.GOLD);
		if (nguoiTrao == null) return;
		Chu.chat(nguoiTrao, p.getScoreboardName() + " đã đứng dậy với tế lực của bạn.", ChatFormatting.GREEN);
		long lan = HoSo.congSo(nguoiTrao, k.khoa("lan"), 1);
		if (lan % Math.max(1, k.nguyen("moc", 3)) == 0 && k.tranGio(nguoiTrao, "qua", 1, k.nguyen("tran_gio_qua", 1)) > 0) k.qua(nguoiTrao, "nl:tro_canh", k.nguyen("qua", 3));
	}

	static void goiBan(KhungCoChe k, ServerPlayer p, int lan) {
		String ten = p.getScoreboardName();
		for (ServerPlayer q : p.level().players())
			if (q != p && q.isAlive() && !Guc.dangGuc(q) && q.distanceTo(p) <= 2 * k.so("tam", 16))
				q.sendSystemMessage(Chu.hien(ten + " đã gục " + lan + " lần. ", ChatFormatting.GOLD).append(Chu.hien("[Trao tế lực]", ChatFormatting.AQUA).withStyle(x -> x.withClickEvent(new ClickEvent.RunCommand("/hienmau " + ten)))));
	}
}

/** Một sổ máu tối đa mượn tạm (một chiều cộng hoặc trừ); bản sửa thuộc tính là tạm, không lưu cùng người chơi. */
final class MauMuon {
	/** Đợt đang có trên một người: tick hết hạn và số máu tối đa cộng hay trừ. */
	private record Dot(int het, double so) {}

	private final Map<UUID, Dot> so = new HashMap<>();
	private final Identifier ma;

	MauMuon(String duoi) {
		ma = Identifier.fromNamespaceAndPath("the-darkness", "trao_te_luc_" + duoi);
	}

	boolean dang(UUID ai) {
		return so.containsKey(ai);
	}

	void quen(UUID ai) {
		so.remove(ai);
	}

	void xoaHet() {
		so.clear();
	}

	void muon(ServerPlayer p, double mau, int lau) {
		so.put(p.getUUID(), new Dot(Nhip2.tick() + lau, mau));
		apLai(p);
		MinecraftServer s = p.level().getServer();
		UUID ai = p.getUUID();
		// hẹn thẳng ở Nhip2 để tắt công tắc giữa chừng vẫn trả lại máu
		Nhip2.sau(lau, () -> { if (so.get(ai) != null && Nhip2.tick() >= so.get(ai).het()) go(s, ai); });
	}

	void apLai(ServerPlayer p) {
		Dot d = so.get(p.getUUID());
		if (d == null || Nhip2.tick() >= d.het()) return;
		p.getAttribute(Attributes.MAX_HEALTH).addOrUpdateTransientModifier(new AttributeModifier(ma, d.so(), AttributeModifier.Operation.ADD_VALUE));
		if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
	}

	void go(MinecraftServer s, UUID ai) {
		so.remove(ai);
		ServerPlayer p = s.getPlayerList().getPlayer(ai);
		if (p == null) return;
		p.getAttribute(Attributes.MAX_HEALTH).removeModifier(ma);
		if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
	}
}
