package dqboss;

import chung.Kiem;
import dq2nen.Kho2;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Zombie;

/** Bấm chuột phải: thân boss thì chặn; khung đánh, vật trưng bày, thú thường và con của máy farm thì không. */
public class ThuChanBam {
	private static boolean chan(Class<? extends Entity> loai, String... the) {
		return ChanBam.chan(loai, List.of(the));
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		List<String> lot = new ArrayList<>();
		for (LoaiBoss l : LoaiBoss.values()) if (!chan(Zombie.class, DqBoss.THE, DqBoss.THE + "." + l.ma)) lot.add(l.ma);
		for (String ma : Kho2.tatCa("boss").keySet()) if (!chan(Wolf.class, DqBoss.THE, DqBoss.THE + "." + ma)) lot.add(ma);
		Kiem.dung("than cua moi boss goc va boss du lieu deu bi chan", lot.isEmpty() && Kho2.tatCa("boss").size() >= 150, Kho2.tatCa("boss").size() + " " + lot);
		Kiem.dung("soi, ky giong, ghast hien mang the boss", chan(Wolf.class, DqBoss.THE) && chan(Axolotl.class, DqBoss.THE) && chan(HappyGhast.class, DqBoss.THE), "");
		Kiem.dung("phan than, ho ve, linh cua tran", chan(Wolf.class, DqBoss.LINH) && chan(Zombie.class, "khac", DqBoss.LINH), DqBoss.LINH);
		Kiem.dung("trum raid cu", chan(Zombie.class, "dqraid", "dqraid.boss"), "");

		Kiem.dung("khung danh VatCham, phien da Pharaoh van bam duoc", !chan(Interaction.class, DqBoss.VAT) && !chan(Interaction.class, DqBoss.THE), "");
		Kiem.dung("vat trung bay thi khong xet", !chan(Display.BlockDisplay.class, DqBoss.VAT), "");
		Kiem.dung("thu thuong: van thuan, van muc duoc", !chan(Wolf.class) && !chan(Axolotl.class, "dq2.quai.ca_nho"), "");
		Kiem.dung("con cua may farm, con dang duoc he khac giu: he ay tu lo", !chan(Wolf.class, "dqmay.sach") && !chan(Wolf.class, "dq2.giu.chuot"), "");
		Kiem.dung("the trung dau chu nhung khong phai boss", !chan(Wolf.class, "dqbossgia"), "");
		Kiem.dung("nguoi choi khong bao gio bi chan", !chan(ServerPlayer.class, DqBoss.THE), "");
		Kiem.xong();
	}
}
