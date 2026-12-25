package quantri;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dqchung.Guc;
import dqchung.LenhChoi;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.AskServer;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Người không phải op chỉ dùng được /tp tới một người đang chơi và các lệnh đăng ký ở dqchung.LenhChoi (/nha, /viec, /skin...). Chặn ở gói tin
 * từ client, nên op, console, function, command block và mod chạy lệnh phía server giữ nguyên quyền.
 */
public final class LenhNguoiChoi {
	/**
	 * Lệnh mà hộp thoại, chữ bấm được hoặc màn hình của mod/datapack trong bộ này tự gửi thay người chơi. Không hiện trong gợi ý.
	 * Thêm mod mới có nút bấm thì phải soi rồi bổ sung ở đây.
	 */
	private static final List<Pattern> CHUA = List.of(
		// hộp thoại: đánh thức boss Elkonia, la bàn quần xã (Ruins and Towers), chọn lối đánh (Fighting Styles), viền giáp (Trims), dây trượt (Catenary)
		Pattern.compile("trigger (elkonia\\.[a-z_]+_face|wu\\.triggereable_thingy|fs\\.menu|Trims_Menu\\.BLUE|Set_Trim|RTD\\.BLUE|catenary\\.dialog)( (set|add) -?\\d{1,9})?"),
		// màn hình thiết bị hầm ngục của MCEndgame
		Pattern.compile("dungeontree|totems"),
		// nút trong khung chat của Arcana Novum
		Pattern.compile("arcana boss teleport|arcana specialEvent action [a-z_]{1,32}"),
		// /wits: chỉ in tên công trình đang đứng
		Pattern.compile("wits"));

	/** Bộ tự kiểm thay danh sách này vì người giả không nằm trong danh sách người chơi. */
	static Function<MinecraftServer, List<ServerPlayer>> dsNguoi = s -> s.getPlayerList().getPlayers();

	private LenhNguoiChoi() {}

	public static boolean biHan(ServerPlayer p) {
		return !p.level().getServer().getPlayerList().isOp(p.nameAndId());
	}

	static boolean duocChua(String lenh) {
		return CHUA.stream().anyMatch(m -> m.matcher(lenh).matches());
	}

	/** Lệnh do client gửi. true = đã xử lý xong ở đây, false = để Minecraft chạy như thường. */
	public static boolean xuLy(ServerPlayer p, String lenh) {
		if (!biHan(p)) return false;
		if (Guc.dangGuc(p)) { // chặn ở đây vì khoá allowCommands=false của Hardcore Revival 26.4.0.1 làm hỏng mọi lệnh của server, kể cả RCON
			bao(p, Guc.CHUA_DUNG, ChatFormatting.RED);
			return true;
		}
		if (duocChua(lenh)) return false;
		if (LenhChoi.chay(p, lenh)) return true;
		String[] tu = (lenh.startsWith("/") ? lenh.substring(1) : lenh).split(" ");
		if (tu.length == 2 && tu[0].equals("tp")) tp(p, tu[1]);
		else bao(p, nhac(), ChatFormatting.RED);
		return true;
	}

	/** Câu nhắc kể đúng những lệnh đang mở cho người thường: hỏi LenhChoi, không chép cứng. */
	static String nhac() {
		return "Bạn chỉ dùng được /tp <tên người chơi>" + LenhChoi.goiY().stream().map(n -> ", /" + n).collect(Collectors.joining());
	}

	private static void bao(ServerPlayer p, String t, ChatFormatting mau) {
		p.sendSystemMessage(DoKho.hien(t, mau));
	}

	private static List<String> ten(ServerPlayer p, String dau) {
		String d = dau.toLowerCase(Locale.ROOT);
		return dsNguoi.apply(p.level().getServer()).stream().filter(q -> q != p && !q.isSpectator()).map(q -> q.getGameProfile().name())
			.filter(n -> n.toLowerCase(Locale.ROOT).startsWith(d)).sorted().toList();
	}

	static void tp(ServerPlayer p, String ten) {
		ServerPlayer q = dsNguoi.apply(p.level().getServer()).stream().filter(x -> x.getGameProfile().name().equalsIgnoreCase(ten)).findFirst().orElse(null);
		if (q == null) {
			bao(p, ten.startsWith("@") ? nhac() : "Không thấy ai tên " + ten + " đang chơi.", ChatFormatting.RED);
			return;
		}
		if (q == p) {
			bao(p, "Bạn đang đứng ở chỗ bạn rồi đó!", ChatFormatting.RED);
			return;
		}
		if (q.isSpectator() || !q.isAlive() || !p.isAlive()) { // bạn đang gục thì vẫn tới được: đó là đường tới cứu
			bao(p, "Chưa tới chỗ " + q.getGameProfile().name() + " được lúc này.", ChatFormatting.RED);
			return;
		}
		ServerLevel w = q.level();
		Vec3 cho = canhBan(w, p, q);
		float yaw = q.getYRot(), pitch = q.getXRot();
		if (cho != null) { // đứng lệch ra thì quay mặt về phía bạn
			yaw = (float) Math.toDegrees(Math.atan2(cho.x - q.getX(), q.getZ() - cho.z));
			pitch = 0;
		} else if (p.getAbilities().mayfly) cho = choDung(w, p, q.position(), o -> DiChuyen.yen(w, o));
		else cho = DiChuyen.choQuayLai(w, p, q.position()); // bạn đang bay cao thì xuống sàn bên dưới: Rơi chậm không đỡ nổi quá chừng 70 khối
		if (cho == null) {
			String ly = choDung(w, p, q.position(), o -> true) == null ? " đang ở chỗ chật quá" : " đang ở sát lửa, dung nham hoặc trên vực";
			bao(p, q.getGameProfile().name() + ly + (Guc.dangGuc(q) ? ", không đưa bạn tới tận nơi được. Chạy tới cứu nhé!" : ", chưa tới được. Chờ bạn ấy sang chỗ khác rồi thử lại nhé."), ChatFormatting.RED);
			return;
		}
		boolean giuChet = DiChuyen.choChet(p.getUUID());
		if (!giuChet) DiChuyen.ghiDiem(p); // để nút Quay lại đưa về chỗ vừa rời
		boolean xuong = !p.getAbilities().mayfly && q.getY() - cho.y > DiChuyen.ROI_DUOC;
		den(p, w, cho, yaw, pitch);
		bao(p, "✦ Đã tới chỗ " + q.getGameProfile().name() + ".", ChatFormatting.GREEN);
		if (xuong) bao(p, "Bạn ấy đang ở trên cao, bạn đứng ngay bên dưới.", ChatFormatting.YELLOW);
		if (giuChet) DiChuyen.baoGiuChet(p);
		bao(q, "✦ " + p.getGameProfile().name() + " vừa tp tới chỗ bạn.", ChatFormatting.GREEN);
		Bridge.LOG.info("[Tp] {} -> {}", p.getGameProfile().name(), q.getGameProfile().name());
	}

	/** Đưa tới chỗ đã chọn (dùng chung với {@link DiChuyen}): dậy khỏi giường, xuống thú, không mang đà cũ. */
	static void den(ServerPlayer p, ServerLevel w, Vec3 cho, float yaw, float pitch) {
		if (p.isSleeping()) p.stopSleeping();
		p.stopRiding();
		p.teleportTo(w, cho.x, cho.y, cho.z, Set.of(), yaw, pitch, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		// chỗ tới ở giữa trời (bạn đang bay): cho rơi chậm để khỏi té chết
		if (!p.getAbilities().flying && w.noCollision(new AABB(cho.x - 0.3, cho.y - 4, cho.z - 0.3, cho.x + 0.3, cho.y, cho.z + 0.3)) && w.getFluidState(net.minecraft.core.BlockPos.containing(cho.x, cho.y - 1, cho.z)).isEmpty()) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200));
		}
	}

	/** Hướng đứng cạnh bạn, tính theo góc so với mặt bạn: sau lưng, rồi hai bên, rồi chéo sau. */
	private static final float[] LECH = {180, 90, -90, 135, -135};

	/**
	 * Cách bạn 1-2 khối, cùng mặt sàn, từ chỗ bạn đi thẳng tới được (không xuyên tường) và an toàn. null = không có chỗ nào như vậy.
	 */
	private static Vec3 canhBan(ServerLevel w, ServerPlayer p, ServerPlayer q) {
		var co = p.getDimensions(net.minecraft.world.entity.Pose.STANDING);
		for (double xa : new double[] {1.5, 1}) {
			for (float goc : LECH) {
				Vec3 huong = Vec3.directionFromRotation(0, q.getYRot() + goc);
				Vec3 v = q.position().add(huong.scale(xa));
				AABB hop = co.makeBoundingBox(v).deflate(1e-7);
				boolean thong = true;
				for (double t = 0.25; t < xa; t += 0.25) thong &= w.noCollision(p, co.makeBoundingBox(q.position().add(huong.scale(t))).deflate(1e-7));
				if (thong && w.noCollision(p, hop) && DiChuyen.coSan(w, p, v) && DiChuyen.yen(w, hop)) return v;
			}
		}
		return null;
	}

	/** Chỗ gần đích mà người này đứng lọt, không kẹt trong khối (đích có thể đang bò hoặc bơi trong khe hẹp), thêm điều kiện cho hộp người đứng. */
	static Vec3 choDung(ServerLevel w, ServerPlayer p, Vec3 goc, Predicate<AABB> duoc) {
		var co = p.getDimensions(net.minecraft.world.entity.Pose.STANDING);
		for (int dy : new int[] {0, 1, -1, 2}) {
			for (int[] d : new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
				Vec3 v = d[0] == 0 && d[1] == 0 ? goc.add(0, dy, 0) : new Vec3(Math.floor(goc.x) + 0.5 + d[0], goc.y + dy, Math.floor(goc.z) + 0.5 + d[1]);
				AABB hop = co.makeBoundingBox(v).deflate(1e-7);
				if (w.noCollision(p, hop) && duoc.test(hop)) return v;
			}
		}
		return null;
	}

	// ---------- Cây lệnh và gợi ý cho người thường ----------
	/**
	 * Từ khoá là "tp" và các lệnh của LenhChoi. Nhánh chữ tự do phía sau để client không coi các lệnh bấm từ hộp thoại là lệnh lạ (khỏi hiện bảng hỏi);
	 * nó không gợi ý gì, còn server vẫn từ chối mọi thứ ngoài danh sách.
	 */
	public static ClientboundCommandsPacket cayLenh() {
		SuggestionProvider<CommandSourceStack> hoiServer = AskServer.INSTANCE.toBrigadier();
		RootCommandNode<CommandSourceStack> goc = new RootCommandNode<>();
		CommandNode<CommandSourceStack> tp = Commands.literal("tp").build();
		tp.addChild(Commands.argument("ten", StringArgument.word()).suggests(hoiServer).executes(c -> 0).build());
		goc.addChild(tp);
		for (String n : LenhChoi.goiY()) {
			CommandNode<CommandSourceStack> nut = Commands.literal(n).executes(c -> 0).build();
			if (n.equals("skin")) nut.addChild(Commands.argument("ten", StringArgument.greedyString()).suggests(hoiServer).executes(c -> 0).build());
			goc.addChild(nut);
		}
		ArgumentCommandNode<CommandSourceStack, String> khac = Commands.argument("lenh", StringArgument.greedyString()).suggests(hoiServer).executes(c -> 0).build();
		goc.addChild(khac);
		return new ClientboundCommandsPacket(goc, new ClientboundCommandsPacket.NodeInspector<CommandSourceStack>() {
			@Override
			public boolean isExecutable(CommandNode<? extends CommandSourceStack> n) {
				return n.getCommand() != null;
			}

			@Override
			public boolean isRestricted(CommandNode<? extends CommandSourceStack> n) {
				return false;
			}
		});
	}

	/** Gợi ý tên lệnh ở chữ đầu và tên người sau "tp "; mọi thứ khác trả rỗng. */
	public static Suggestions goiY(ServerPlayer p, String dong) {
		int dau = dong.startsWith("/") ? 1 : 0;
		String s = dong.substring(dau);
		if (s.indexOf(' ') < 0) {
			SuggestionsBuilder b = new SuggestionsBuilder(dong, dau);
			Stream.concat(Stream.of("tp"), LenhChoi.goiY().stream()).filter(n -> n.startsWith(s)).forEach(b::suggest);
			return b.build();
		}
		if (s.startsWith("skin ") && s.indexOf(' ', 5) < 0 && LenhChoi.co("skin")) {
			SuggestionsBuilder b = new SuggestionsBuilder(dong, dau + 5);
			Skin.goiY().stream().filter(n -> n.startsWith(s.substring(5))).forEach(b::suggest);
			return b.build();
		}
		if (!s.startsWith("tp ") || s.indexOf(' ', 3) >= 0) return Suggestions.empty().join();
		SuggestionsBuilder b = new SuggestionsBuilder(dong, dau + 3);
		ten(p, s.substring(3)).forEach(b::suggest);
		return b.build();
	}
}
