package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.predicates.NbtPredicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * Hạ boss lần đầu thì được cộng máu tối đa vĩnh viễn, boss càng mạnh càng nhiều. Danh sách ở config/quantri-boss.json.
 * Ai đã hạ boss nào lưu ở world/quantri/timboss.json; máu tính lại từ đó nên không cộng trùng và không mất khi chết.
 * Boss không thuộc mod dqboss (mod đó tự thưởng) còn cho thêm kinh nghiệm mỗi lần hạ, mạnh càng nhiều.
 */
final class TimBoss {
	static final Identifier MA = Identifier.fromNamespaceAndPath("quantri", "boss/tim");
	private static final Identifier SOM = Identifier.fromNamespaceAndPath("quantri", "som");
	/** Góp từ chừng này máu của boss trở lên thì được tính là cùng hạ. */
	private static final double GOP_IT_NHAT = 0.03;

	record Boss(String ma, String hien, int mau, EntityType<?> loai, Set<String> the, String ten, double mauTu, @Nullable CompoundTag nbt, boolean som) {
		boolean khop(LivingEntity e) {
			return e.getType() == loai && e.getMaxHealth() >= mauTu
				&& (the.isEmpty() || the.stream().anyMatch(e.entityTags()::contains))
				&& (ten.isEmpty() || e.hasCustomName() && e.getCustomName().getString().contains(ten))
				&& (nbt == null || NbtUtils.compareNbt(nbt, NbtPredicate.getEntityTagToCompare(e), true));
		}
	}

	private static final Map<String, Boss> boss = new LinkedHashMap<>();
	private static final Map<EntityType<?>, List<Boss>> theoLoai = new HashMap<>();
	private static final Map<UUID, Set<String>> daHa = new TreeMap<>();
	/** boss đang đánh -> người chơi -> sát thương đã gây. Giữ 64 con gần nhất. */
	private static final Map<UUID, Map<UUID, Float>> gop = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<UUID, Map<UUID, Float>> e) {
			return size() > 64;
		}
	};
	/** Con đã phát kinh nghiệm: boss có "som" có thể đi qua đây nhiều lần. */
	private static final Map<UUID, Boolean> daThuong = new LinkedHashMap<>() {
		@Override
		protected boolean removeEldestEntry(Map.Entry<UUID, Boolean> e) {
			return size() > 64;
		}
	};
	private static Path file;
	/** Sổ đọc không được: đừng rút tim đang có của ai. */
	private static boolean soHong;

	private TimBoss() {}

	static void dangKy() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> {
			if (nguon.getEntity() instanceof ServerPlayer p && tim(e) != null) ghiGop(e, p, nhan);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register(TimBoss::khiChet);
		// boss có "som": mod của nó chặn cái chết rồi tự cho biến mất, nên phải ghi công trước khi tới lượt mod đó
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(SOM, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.register(SOM, (e, nguon, st) -> {
			Boss b = tim(e);
			if (b != null && b.som) khiChet(e, nguon);
			return true;
		});
		ServerPlayerEvents.JOIN.register(TimBoss::apDung);
		ServerPlayerEvents.AFTER_RESPAWN.register((cu, moi, conSong) -> {
			apDung(moi);
			HieuUngGiap.capNhat(moi);
			if (!conSong) moi.setHealth(moi.getMaxHealth()); // game hồi đầy theo mức 10 tim trước khi máu cộng thêm được gắn
		});
	}

	// ---------- Danh sách và sổ ----------
	static void mo(MinecraftServer s) {
		docDanhSach(FabricLoader.getInstance().getConfigDir().resolve("quantri-boss.json"));
		file = s.getWorldPath(LevelResource.ROOT).resolve("quantri/timboss.json");
		daHa.clear();
		gop.clear();
		soHong = false;
		if (!Files.exists(file)) return;
		try {
			for (var e : JsonParser.parseString(Files.readString(file)).getAsJsonObject().entrySet()) {
				try {
					Set<String> ds = new LinkedHashSet<>();
					e.getValue().getAsJsonArray().forEach(x -> ds.add(x.getAsString()));
					daHa.put(UUID.fromString(e.getKey()), ds);
				} catch (RuntimeException x) {
					soHong = true;
					Bridge.LOG.error("[TimBoss] bo qua muc hong {}: {}", e.getKey(), x.toString());
				}
			}
		} catch (Exception e) {
			soHong = true;
			Bridge.LOG.error("[TimBoss] khong doc duoc {}", file, e);
		}
		if (soHong) {
			try {
				Files.copy(file, file.resolveSibling("timboss.loi.json"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException x) {
				Bridge.LOG.error("[TimBoss] khong giu duoc ban loi", x);
			}
		}
	}

	static void docDanhSach(Path f) {
		boss.clear();
		theoLoai.clear();
		if (!Files.exists(f)) return;
		JsonArray ds;
		try {
			ds = JsonParser.parseString(Files.readString(f)).getAsJsonObject().getAsJsonArray("boss");
		} catch (Exception e) {
			Bridge.LOG.error("[TimBoss] khong doc duoc {}: {}", f, e.toString());
			return;
		}
		for (JsonElement x : ds) {
			try {
				JsonObject o = x.getAsJsonObject();
				var loai = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(o.get("loai").getAsString())).orElseThrow(() -> new IllegalArgumentException("khong co quai nay"));
				Set<String> the = new LinkedHashSet<>();
				if (o.has("the")) {
					if (o.get("the").isJsonArray()) o.getAsJsonArray("the").forEach(t -> the.add(t.getAsString()));
					else the.add(o.get("the").getAsString());
				}
				int mau = o.get("mau").getAsInt();
				if (mau < 1 || mau > 40) throw new IllegalArgumentException("mau phai tu 1 den 40");
				Boss b = new Boss(o.get("ma").getAsString(), o.get("hien").getAsString(), mau, loai, the, o.has("ten") ? o.get("ten").getAsString() : "", o.has("mauTu") ? o.get("mauTu").getAsDouble() : 0,
					o.has("nbt") ? TagParser.parseCompoundFully(o.get("nbt").getAsString()) : null, o.has("som") && o.get("som").getAsBoolean());
				if (boss.putIfAbsent(b.ma, b) != null) throw new IllegalArgumentException("trung ma");
				theoLoai.computeIfAbsent(loai, k -> new ArrayList<>()).add(b);
			} catch (Exception e) {
				Bridge.LOG.error("[TimBoss] bo qua {}: {}", x, e.toString());
			}
		}
		Bridge.LOG.info("[TimBoss] {} boss, tong {} mau", boss.size(), boss.values().stream().mapToInt(Boss::mau).sum());
	}

	private static void luu() {
		if (file == null) return;
		JsonObject o = new JsonObject();
		daHa.forEach((id, ds) -> {
			JsonArray a = new JsonArray();
			ds.forEach(a::add);
			o.add(id.toString(), a);
		});
		try {
			Files.createDirectories(file.getParent());
			Path tam = file.resolveSibling("timboss.json.tmp");
			Files.writeString(tam, o.toString());
			Files.move(tam, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			Bridge.LOG.error("[TimBoss] khong luu duoc {}", file, e);
		}
	}

	/** Chỉ cho bộ tự kiểm. */
	static void quen(UUID id) {
		if (daHa.remove(id) != null) luu();
	}

	static @Nullable Boss tim(LivingEntity e) {
		for (Boss b : theoLoai.getOrDefault(e.getType(), List.of())) if (b.khop(e)) return b;
		return null;
	}

	static List<Boss> cacBoss() {
		return List.copyOf(boss.values());
	}

	static int soBoss() {
		return boss.size();
	}

	// ---------- Hạ boss ----------
	private static void ghiGop(LivingEntity e, ServerPlayer p, float nhan) {
		gop.computeIfAbsent(e.getUUID(), k -> new HashMap<>()).merge(p.getUUID(), nhan, Float::sum);
	}

	private static void khiChet(LivingEntity e, DamageSource nguon) {
		Boss b = tim(e);
		if (b == null || e.entityTags().contains("dqboss.khongqua")) return; // boss gọi không quà (dqboss.RaidApi)
		Set<UUID> duoc = new LinkedHashSet<>();
		if (nguon.getEntity() instanceof ServerPlayer p) duoc.add(p.getUUID());
		if (e.getKillCredit() instanceof ServerPlayer p) duoc.add(p.getUUID());
		var g = gop.remove(e.getUUID());
		if (g != null) g.forEach((id, st) -> {
			if (st >= e.getMaxHealth() * GOP_IT_NHAT) duoc.add(id);
		});
		MinecraftServer s = e.level().getServer();
		if (s == null || duoc.isEmpty()) return;
		// bị /kill dọn đi thì không phải ai hạ được
		if (!nguon.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL) && b.the.stream().noneMatch(t -> t.startsWith("dqboss.")) && daThuong.put(e.getUUID(), true) == null) {
			int xp = kinhNghiem(b.mau, e.getMaxHealth());
			for (UUID id : duoc) {
				ServerPlayer p = s.getPlayerList().getPlayer(id);
				if (p == null && nguon.getEntity() instanceof ServerPlayer q && q.getUUID().equals(id)) p = q;
				if (p == null) continue;
				p.giveExperiencePoints(xp);
				p.sendSystemMessage(DoKho.hien("✦ Hạ " + b.hien + ": +" + xp + " điểm kinh nghiệm!", ChatFormatting.AQUA));
			}
		}
		List<String> ten = new ArrayList<>();
		boolean moi = false;
		for (UUID id : duoc) {
			if (!daHa.computeIfAbsent(id, k -> new LinkedHashSet<>()).add(b.ma)) continue;
			moi = true; // người đã thoát game vẫn được ghi, vào lại là có
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p == null && nguon.getEntity() instanceof ServerPlayer q && q.getUUID().equals(id)) p = q;
			if (p == null) continue;
			apDung(p);
			p.heal(b.mau);
			ten.add(p.getGameProfile().name());
			p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1, 0.7f);
		}
		if (!moi) return;
		luu();
		if (!ten.isEmpty()) {
			s.getPlayerList().broadcastSystemMessage(DoKho.hien("❤ " + String.join(", ", ten) + " hạ " + b.hien + " lần đầu: +" + soTim(b.mau) + " tim vĩnh viễn!", ChatFormatting.LIGHT_PURPLE), false);
		}
	}

	/** Điểm kinh nghiệm mỗi người tham gia: theo số tim thưởng và máu tối đa của con boss. */
	static int kinhNghiem(int mau, float mauToiDa) {
		return 250 * mau + 2 * (int) Math.min(mauToiDa, 2000);
	}

	private static int cong(UUID id) {
		int t = 0;
		for (String ma : daHa.getOrDefault(id, Set.of())) {
			Boss b = boss.get(ma);
			if (b != null) t += b.mau;
		}
		return t;
	}

	/** Gắn đúng số máu trong sổ; modifier lưu cùng người chơi để lúc nạp không bị cắt máu. */
	static void apDung(ServerPlayer p) {
		var a = p.getAttribute(Attributes.MAX_HEALTH);
		if (a == null) return;
		int v = cong(p.getUUID());
		var cu = a.getModifier(MA);
		if (soHong && cu != null && cu.amount() > v) return;
		if (v == 0) {
			if (cu != null) a.removeModifier(MA);
		} else if (cu == null || cu.amount() != v) {
			a.addOrReplacePermanentModifier(new AttributeModifier(MA, v, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	private static String soTim(int mau) {
		return mau % 2 == 0 ? "" + mau / 2 : mau / 2 + ",5";
	}

	// ---------- /timboss ----------
	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("timboss").executes(c -> {
			ServerPlayer p = c.getSource().getPlayerOrException();
			Set<String> co = daHa.getOrDefault(p.getUUID(), Set.of());
			List<String> roi = new ArrayList<>();
			List<String> chua = new ArrayList<>();
			for (Boss b : boss.values()) (co.contains(b.ma) ? roi : chua).add(b.hien + " (+" + soTim(b.mau) + ")");
			c.getSource().sendSuccess(() -> DoKho.hien("❤ Tim từ boss: +" + soTim(cong(p.getUUID())) + ", đã hạ " + roi.size() + "/" + boss.size() + " boss.", ChatFormatting.LIGHT_PURPLE), false);
			if (!roi.isEmpty()) c.getSource().sendSuccess(() -> DoKho.hien("Đã hạ: " + String.join(", ", roi), ChatFormatting.GREEN), false);
			if (!chua.isEmpty()) c.getSource().sendSuccess(() -> DoKho.hien("Chưa hạ: " + String.join(", ", chua), ChatFormatting.GRAY), false);
			return roi.size();
		}));
	}
}
