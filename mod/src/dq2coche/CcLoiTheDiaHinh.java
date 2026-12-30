package dq2coche;

import dq2nen.CoChe;
import dq2nen.KhungCoChe;

/** Lợi thế địa hình: đánh từ chỗ cao hơn thì đau hơn, bị đánh từ trên cao thì cũng đau hơn. Mẫu cho cơ chế dùng lớp sát thương. */
public final class CcLoiTheDiaHinh implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		double chenh = k.so("chenh", 1.5), gay = k.so("gay", 1.12), chiu = k.so("chiu", 1.08);
		k.lopDon(d -> {
			double cao = d.nguoi().getY() - d.doi().getY();
			if (d.nguoiDanh()) return cao >= chenh ? gay : 1;
			return -cao >= chenh ? chiu : 1;
		});
	}
}
