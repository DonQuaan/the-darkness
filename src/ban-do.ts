import BANDO_HTML from "./bando.html";
import CONGTRINH from "./congtrinh.json";
import CT_MIEN from "./congtrinh-mien.json"; // tools/tao_ct_mien.py

const CT_JSON = JSON.stringify({ ...CONGTRINH, ct: { ...CONGTRINH.ct, ...CT_MIEN } });
const CSP_BANDO = "default-src 'self'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; frame-ancestors 'self'"; // trang quản trị nhúng được

/** Trang bản đồ và bảng công trình: dữ liệu tĩnh, dùng chung cho Worker game và Worker trang tải. */
export function trangBanDo(duong: string): Response | null {
	// no-transform: Cloudflare không chèn script đo lượt xem (CSP chặn nó, console báo lỗi)
	if (duong === "/map") return new Response(BANDO_HTML, { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store, no-transform", "content-security-policy": CSP_BANDO, "x-content-type-options": "nosniff" } });
	if (duong === "/map/ct.json") return new Response(CT_JSON, { headers: { "content-type": "application/json; charset=utf-8", "cache-control": "public, max-age=3600" } });
	return null;
}
