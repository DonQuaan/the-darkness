package dqboss;

import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Tính khí của một trận (công tắc boss15.ngaunhien): đổi nhịp nghỉ và trọng số chiêu. */
enum TinhKhi {
	HUNG_HANG("hung hăng", 0.9),
	MUU_MO("mưu mô", 1),
	THU_THE("thủ thế", 1.1);

	/** Phần boss tự khai; trongSo: tên chiêu -> 1..4, null hoặc thiếu tên thì 2. */
	/** nhu: tỷ lệ đem đòn giả ra khi rút đúng chiêu bị giả, Tran kẹp tối đa 0,3. */
	record Rieng(String ten, double heNghi, @Nullable Map<String, Integer> trongSo, double nhu) {
		Rieng(String ten, double heNghi, @Nullable Map<String, Integer> trongSo) {
			this(ten, heNghi, trongSo, 0.1);
		}
	}

	final Rieng macDinh;

	TinhKhi(String ten, double heNghi) {
		macDinh = new Rieng(ten, heNghi, null);
	}

	Rieng cua(LoaiBoss l) {
		return l.tinhKhi == null ? macDinh : l.tinhKhi.getOrDefault(this, macDinh);
	}
}
