package dqdathat;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

/** Bảy họ đất: mã, nhạc cụ, bước hay dùng. */
enum HoDat {
	NUOC("nuoc", NoteBlockInstrument.CHIME, -2, -1, 1, 2),
	DAMLAY("damlay", NoteBlockInstrument.DIDGERIDOO, -1, 0, 1),
	TUYET("tuyet", NoteBlockInstrument.BELL, -3, -1, 1, 3),
	KHONONG("khonong", NoteBlockInstrument.BANJO, -3, -2, 2, 3),
	RUNG("rung", NoteBlockInstrument.FLUTE, -2, -1, 0, 1, 2),
	NUI("nui", NoteBlockInstrument.XYLOPHONE, -3, -1, 1, 3),
	DONGCO("dongco", NoteBlockInstrument.HARP, -2, -1, 1, 2);

	private static final List<String> LAY = List.of("swamp", "bog", "marsh", "bayou", "fen");

	final String ma;
	final NoteBlockInstrument nhacCu;
	final int[] buoc;

	HoDat(String ma, NoteBlockInstrument nhacCu, int... buoc) {
		this.ma = ma;
		this.nhacCu = nhacCu;
		this.buoc = buoc;
	}

	/** Xét theo thứ tự khai; không khớp gì thì là đồng cỏ. */
	static HoDat cua(Holder<Biome> b) {
		if (b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_RIVER) || b.is(BiomeTags.IS_BEACH)) return NUOC;
		String ten = b.unwrapKey().map(k -> k.identifier().getPath()).orElse("");
		if (b.is(Biomes.SWAMP) || b.is(Biomes.MANGROVE_SWAMP) || LAY.stream().anyMatch(ten::contains)) return DAMLAY;
		float nhiet = b.value().getBaseTemperature();
		if (nhiet < 0.15F) return TUYET;
		if (b.is(BiomeTags.IS_BADLANDS) || b.is(BiomeTags.IS_SAVANNA) || nhiet >= 1.5F) return KHONONG;
		if (b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_JUNGLE) || b.is(BiomeTags.IS_TAIGA)) return RUNG;
		if (b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL)) return NUI;
		return DONGCO;
	}
}
