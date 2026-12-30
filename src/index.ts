import { DurableObject } from "cloudflare:workers";
import { version as BAN } from "../package.json";
import BANDO_HTML from "./bando.html";
import { baoCapNhat } from "./caidat";
import CONGTRINH from "./congtrinh.json";
import { KIEU, SoPhien, type Dau, type Noi } from "./duongham";
import PANEL_HTML from "./panel.html";

interface Env {
	MC: DurableObjectNamespace<McServer>;
	ADMIN_KEY: string; // secret: khóa bật/tắt server
	INSTANCE: string;
	MEMORY: string;
	WHITELIST: string;
	OPS: string;
	PUBLIC_ADDRESS: string;
	RESET_WORLD?: string; // mã làm mới thế giới, mỗi mã chỉ chạy một lần (xem mod/src/quantri/DonTheGioi.java)
	WORLD: R2Bucket; // bản lưu thế giới (dùng lại được qua mọi lần cập nhật image)
	DISCORD_WEBHOOK?: string; // secret tuỳ chọn: mod dqchung gửi tin lên Discord, thiếu thì thôi
}

const BACKUP_KEY = /^(world\/[\w-]+\.tar\.gz|inc\/man\/[\w-]+\.gz)$/; // kiểu cũ (nén cả thế giới) | kiểu mới (chỉ phần đổi)
// Tải thế giới đang chạy: chép ra một bản yên rồi mới đóng gói. Chép xong mà còn tệp đổi thì chép lại đúng tệp đó.
// Thoát 3: năm lượt vẫn chưa yên; 4: đang có lượt khác; 5: đĩa không đủ chỗ (phải dư gấp đôi thế giới, chừa chỗ cho game ghi).
const TAI_THE_GIOI = `cd /data || exit 2
exec 9> .tai.lock; flock -n 9 || exit 4
rm -rf .tai-[0-9]*
[ "$(df -k --output=avail . | tail -1)" -gt "$(( $(du -sk world | cut -f1) * 2 ))" ] || exit 5
D=.tai-$$; T=; trap 'kill $T 2>/dev/null; rm -rf "$D"' EXIT; trap 'exit 143' TERM; mkdir "$D" || exit 2
ke() { (cd "$1" && find . -type f -printf '%s %T@ %P\\n' | sort); }
for i in 1 2 3 4 5; do
  cp -a -u world "$D/" 2>/dev/null
  (cd "$D/world" && find . -type f) | while IFS= read -r f; do [ -e "world/$f" ] || rm -f "$D/world/$f"; done
  if [ "$(ke world)" = "$(ke "$D/world")" ]; then tar -czf - -C "$D" world & T=$!; wait $T; exit; fi
  sleep 2
done
exit 3`;
const packKey = (name: string) => `inc/pack/${name}.bin`;
const manKey = (id: string) => `inc/man/${id}.gz`;
interface Saved { id: string; at: number; size: number; added: number; packs: string[]; pin?: boolean; ban?: string } // ban: bản lưu ngay trước khi lên bản này
// Lưu hoặc bật lại đang hỏng (nhớ ở khoá "suCo", mỗi việc một ô); soLan: số lần liền của cùng một việc, thuLai: lúc thử lại, nghi: đang giãn ra cho đỡ tốn
interface SuCo { viec: "luu" | "bat"; luc: number; loi: string; soLan: number; thuLai?: number; nghi?: boolean }
type SoSuCo = Partial<Record<SuCo["viec"], SuCo>>;
interface Prepared { id: string; packBytes: number; goi: { ten: string; co: number; sha256: string }[]; manifestBytes: number; manifestSha256: string; changed: number; size: number; full: boolean; stallMs: number; ms: number; packs: string[] }

/** Giữ dày ở gần, thưa dần về xa: mọi bản trong 1 giờ, mỗi giờ một bản trong 24 giờ, mỗi ngày một bản trong `days` ngày. */
function keepSaved(list: Saved[], days: number, now: number): Saved[] {
	const seen = new Set<string>();
	return [...list].sort((a, b) => b.at - a.at).filter((s, i) => {
		const age = now - s.at;
		if (i < 5 || s.pin || s.ban || age < 3_600_000) return true;
		const slot = age < 86_400_000 ? "h" + Math.floor(s.at / 3_600_000) : age < days * 86_400_000 ? "d" + Math.floor(s.at / 86_400_000) : "";
		if (!slot || seen.has(slot)) return false;
		seen.add(slot);
		return true;
	});
}

// Cài đặt chỉnh từ trang quản trị; áp dụng ở lần bật kế tiếp
const DEFAULTS = {
	autosave: true, autosaveMinutes: 3, idleHours: 48, autoWake: true,
	noiLai: false, // đường hầm nối lại được (kiểu dq2); tắt thì client mới cũng đi kiểu cũ và giữ hạn chờ của game gốc
	difficulty: "normal", maxPlayers: 10, viewDistance: 8, simulationDistance: 6,
	motd: "Server ban be", whitelist: false,
	gamemode: "survival", forceGamemode: false, allowFlight: true, spawnProtection: 0,
	playerIdleTimeout: 0, entityRange: 100, compression: 256, hideOnlinePlayers: false,
	keepDays: 7, announceOn: false, announce: "", announceMinutes: 30,
	keepInventory: true, notifyStop: false,
	// loại thông báo được hiện trong khung chat của game; mặc định không loại nào
	chatJoin: false, chatDeath: false, chatAdvancement: false, chatAdmin: false, chatOther: false, chatReply: false, chatClient: false,
};
const CHAT_KINDS = { chatJoin: "join", chatDeath: "death", chatAdvancement: "advancement", chatAdmin: "admin", chatOther: "other", chatReply: "reply", chatClient: "client" } as const;
const chatShow = (s: Settings) => (Object.keys(CHAT_KINDS) as (keyof typeof CHAT_KINDS)[]).filter((k) => s[k]).map((k) => CHAT_KINDS[k]).join(",");
type Settings = typeof DEFAULTS;

function cleanSettings(input: unknown, base: Settings): Settings {
	const v = (input ?? {}) as Record<string, unknown>;
	const int = (x: unknown, lo: number, hi: number, d: number) =>
		Number.isInteger(x) && (x as number) >= lo && (x as number) <= hi ? (x as number) : d;
	const bool = (x: unknown, d: boolean) => (typeof x === "boolean" ? x : d);
	const pick = (x: unknown, list: string[], d: string) => (list.includes(x as string) ? (x as string) : d);
	const text = (x: unknown, max: number, d: string) =>
		typeof x === "string" ? x.replace(/[\x00-\x1f]/g, " ").trim().slice(0, max) : d;
	return {
		autosave: bool(v.autosave, base.autosave),
		autosaveMinutes: int(v.autosaveMinutes, 1, 120, base.autosaveMinutes),
		idleHours: int(v.idleHours, 0, 720, base.idleHours),
		autoWake: bool(v.autoWake, base.autoWake),
		noiLai: bool(v.noiLai, base.noiLai),
		difficulty: pick(v.difficulty, ["peaceful", "easy", "normal", "hard"], base.difficulty),
		maxPlayers: int(v.maxPlayers, 1, 20, base.maxPlayers),
		viewDistance: int(v.viewDistance, 4, 16, base.viewDistance),
		simulationDistance: int(v.simulationDistance, 4, 12, base.simulationDistance),
		motd: text(v.motd, 59, base.motd),
		whitelist: bool(v.whitelist, base.whitelist),
		gamemode: pick(v.gamemode, ["survival", "creative", "adventure", "spectator"], base.gamemode),
		forceGamemode: bool(v.forceGamemode, base.forceGamemode),
		allowFlight: bool(v.allowFlight, base.allowFlight),
		spawnProtection: int(v.spawnProtection, 0, 64, base.spawnProtection),
		playerIdleTimeout: int(v.playerIdleTimeout, 0, 240, base.playerIdleTimeout),
		entityRange: int(v.entityRange, 50, 200, base.entityRange),
		compression: int(v.compression, -1, 4096, base.compression),
		hideOnlinePlayers: bool(v.hideOnlinePlayers, base.hideOnlinePlayers),
		keepDays: int(v.keepDays, 1, 60, base.keepDays),
		announceOn: bool(v.announceOn, base.announceOn),
		announce: text(v.announce, 200, base.announce),
		keepInventory: bool(v.keepInventory, base.keepInventory),
		notifyStop: bool(v.notifyStop, base.notifyStop),
		chatJoin: bool(v.chatJoin, base.chatJoin),
		chatDeath: bool(v.chatDeath, base.chatDeath),
		chatAdvancement: bool(v.chatAdvancement, base.chatAdvancement),
		chatAdmin: bool(v.chatAdmin, base.chatAdmin),
		chatOther: bool(v.chatOther, base.chatOther),
		chatReply: bool(v.chatReply, base.chatReply),
		chatClient: bool(v.chatClient, base.chatClient),
		announceMinutes: int(v.announceMinutes, 5, 240, base.announceMinutes),
	};
}

const BRIDGE_PORT = 8081; // mod quantri trong server
const GAME_PORT = 25565;
const MAX_TUNNELS = 60;
const HISTORY = 200;
const ADMIN_PATHS = ["log", "logfile", "members", "member", "cmd", "check", "history", "stats", "rules", "mods", "settings", "backups", "kho", "kho/chuyen", "kho/banluu", "kho/hoantac", "dotkich", "bando", "bando/tam", "bando/o", "bando/nhiet", "bando/diem", "bando/may", "bando/so", "bando/nap", "bando/ct", "bando/ds", "may", "congtac", "sodo"].map((n) => "/api/" + n);
// kiểm đầu vào của kho đồ, raid và bản đồ
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const CHIEU = /^[a-z0-9_.-]{1,64}:[a-z0-9_./-]{1,64}$/;
const O_KHO = /^(tay|tui|giap|phu|ender|trinkets)\.[\w./:#-]{1,64}$/;
const DANG_LUU = "Đang lưu hoặc tắt server, chờ một chút rồi bấm lại."; // đồ đổi chủ giữa lúc chụp thì bản lưu bị nhân đôi hoặc mất đồ
const MA_BAN = /^[\w.:-]{1,80}$/;
function soNguyen(s: string | null, lo: number, hi: number): number | null {
	if (s === null || !/^-?\d{1,9}$/.test(s)) return null;
	const n = Number(s);
	return n >= lo && n <= hi ? n : null;
}

// ---------- Máy farm ----------
/** Đổi yêu cầu từ trang thành yêu cầu gửi mod, chỉ giữ đúng các trường đã kiểm; sai thì null. */
function yeuCauMay(b: Record<string, unknown> | null): { than: Record<string, unknown>; nhan: string } | null {
	const { viec, id, ten, chieu, x, y, z, ep } = b ?? {};
	if (viec === "go" || viec === "bat" || viec === "tat") {
		if (typeof id !== "string" || !/^m\d{1,9}$/.test(id)) return null;
		return { than: { viec, id }, nhan: { go: "gỡ", bat: "bật", tat: "tắt" }[viec] + " máy farm " + id };
	}
	if (viec !== "thu" && viec !== "dat") return null;
	const trong = (v: unknown, max: number) => Number.isInteger(v) && Math.abs(v as number) <= max;
	if (typeof ten !== "string" || !/^[\w.+-]{1,40}$/.test(ten) || typeof chieu !== "string" || !CHIEU.test(chieu)) return null;
	if (!trong(x, 30_000_000) || !trong(y, 2048) || !trong(z, 30_000_000) || (ep !== undefined && typeof ep !== "boolean")) return null;
	return { than: { viec, ten, chieu, x, y, z, ep: ep === true }, nhan: `dán máy farm ${ten} tại ${x} ${y} ${z} (${chieu.replace("minecraft:", "")}${ep === true ? ", dán đè" : ""})` };
}

// ---------- Bản đồ ----------
// việc (đuôi đường dẫn) -> đường của mod
const MOD_BANDO: Record<string, string> = { quet: "/bando", tam: "/bando/tam", o: "/bando/o", nhiet: "/bando/nhiet", diem: "/bando/diem", may: "/may", so: "/bando/so", nap: "/bando/nap", ct: "/bando/ct", ds: "/bando/ds" };
// người lạ xem bản đồ: mỗi câu trả lời dùng lại một lúc (ms), số lần thật sự hỏi server bị chặn theo cửa sổ 10 giây
const TUOI_BANDO: Record<string, number> = { status: 5000, tam: 10_000, o: 20_000, nhiet: 10_000, diem: 10_000, quet: 5000, may: 10_000, so: 3000, ct: 10_000, ds: 30_000 };
// ô bản đồ đi theo loạt tới 80 cái mỗi khung nhìn (kể cả ô chưa ai tới và lần hỏi lại) nên đếm riêng, khỏi ăn hết lượt của tâm, danh sách, điểm bấm
const LUOT = { o: { ip: 400, chung: 1200 }, khac: { ip: 200, chung: 500 }, nap: { ip: 5, chung: 30 } };
const NHO_BANDO = 400;
const CT_JSON = JSON.stringify(CONGTRINH);
// cùng hình với cai-dat/favicon.svg (trang tải)
const FAVICON = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32"><rect width="32" height="32" rx="6" fill="#000"/><path d="M16 4 27 10 16 16 5 10z" fill="#fff"/><path d="M5 10 16 16v12L5 22z" fill="#999"/><path d="M27 10 16 16v12l11-6z" fill="#5c5c5c"/><path d="M5 10l11 6v4l-3-1v-3l-3-1v3l-5-3z" fill="#fff"/></svg>`;
const CSP_BANDO = "default-src 'self'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; frame-ancestors 'self'"; // trang quản trị nhúng được

/** Chỉ lấy đúng những tham số đã biết (không bao giờ có congKhai của người gọi); sai thì null. */
function thamSoBanDo(viec: string, q: URLSearchParams): Record<string, unknown> | null {
	if (viec === "tam") return {};
	if (viec === "may") return { viec: "ds" };
	if (viec === "ds") return {};
	const chieu = q.get("chieu") ?? "";
	if (viec === "so" && !chieu) return {};
	if (!CHIEU.test(chieu)) return null;
	if (viec === "nhiet" || viec === "so") return { chieu };
	if (viec === "ct") {
		const muc = soNguyen(q.get("muc"), 0, 1), tx = soNguyen(q.get("tx"), -8000, 8000), tz = soNguyen(q.get("tz"), -8000, 8000);
		return muc === null || tx === null || tz === null ? null : { chieu, muc, tx, tz };
	}
	if (viec === "o") {
		const buoc = Number(q.get("buoc"));
		if (![16, 32, 64].includes(buoc)) return null;
		const max = Math.floor(30_000_000 / (64 * buoc));
		const tx = soNguyen(q.get("tx"), -max, max), tz = soNguyen(q.get("tz"), -max, max);
		return tx === null || tz === null ? null : { chieu, buoc, tx, tz };
	}
	const x = soNguyen(q.get("x"), -30_000_000, 30_000_000), z = soNguyen(q.get("z"), -30_000_000, 30_000_000);
	if (x === null || z === null) return null;
	if (viec === "diem") return { chieu, x, z };
	const r = soNguyen(q.get("r"), 1, 8000), tu = soNguyen(q.get("tu") ?? "0", 0, 6000);
	return r === null || tu === null ? null : { chieu, x, z, r, tu };
}
/** Nút nạp thêm công trình. Không ghi chiều = để server chọn (công khai) hoặc mọi chiều (quản trị). Sai thì null. */
function thamSoNap(b: Record<string, unknown>, congKhai: boolean): Record<string, unknown> | null {
	const so = (v: unknown, lo: number, hi: number) => soNguyen(v === undefined || v === null ? null : String(v), lo, hi);
	const p: Record<string, unknown> = {};
	if (!congKhai && b.viec === "dung") return { viec: "dung" };
	if (b.chieu) {
		if (typeof b.chieu !== "string" || !CHIEU.test(b.chieu)) return null;
		p.chieu = b.chieu;
	}
	if (b.x !== undefined || b.z !== undefined) {
		p.x = so(b.x, -30_000_000, 30_000_000);
		p.z = so(b.z, -30_000_000, 30_000_000);
		if (p.x === null || p.z === null) return null;
	}
	if (congKhai) return p;
	const r = so(b.r, 1, 100_000);
	return r === null ? null : { ...p, viec: "chay", r };
}
/**
 * Máy farm cho lớp bản đồ: chỉ giữ thứ người xem cần (không mã máy, người đặt, số đo). Máy đang dán hoặc gỡ thì chưa hiện.
 * Toạ độ là chân cột dịch chuyển, không có thì chỗ đứng, không nữa thì giữa máy.
 */
function mayChoBanDo(data: Record<string, unknown>, congKhai: boolean) {
	type May = { ten: string; chieu: string; trangThai: string; congTac: string; hop: number[]; cho?: number[]; cot?: number[]; bien?: string[] };
	if (!Array.isArray(data.may)) throw new Error("mod không trả danh sách máy");
	const tt = (data.thongTin ?? {}) as Record<string, { tenHien?: string } | undefined>;
	return {
		may: (data.may as May[]).filter((m) => m.trangThai === "xong").map((m) => {
			const giua = (i: number) => Math.floor((m.hop[i]! + m.hop[i + 3]!) / 2);
			const [x, y, z] = m.cot ?? m.cho ?? [giua(0), giua(1), giua(2)];
			return {
				ten: tt[m.ten]?.tenHien ?? m.ten, chieu: m.chieu, x, y, z, cot: !!m.cot, cachDung: m.bien ?? [],
				// công khai không nói máy chạy hay tắt: chunk vừa nạp mới đọc được cần gạt, nên đổi trạng thái là lộ có người vừa tới gần
				chay: congKhai || (m.congTac !== "bat" && m.congTac !== "tat") ? null : m.congTac === "bat",
				...(!congKhai && m.congTac === "chua-nap" && { chuaNap: true }),
			};
		}),
	};
}
const METRICS_PORT = 8080;
const TICK_MS = 30_000; // chu kỳ kiểm tra
const KEEPALIVE_MS = 5 * 60_000; // an toàn: DO im lặng 5 phút thì container tự tắt
const STARTUP_GRACE_MS = 10 * 60_000; // quá 10 phút không phản hồi thì dựng lại từ bản lưu

export default {
	async fetch(request: Request, env: Env): Promise<Response> {
		// trang bản đồ và bảng công trình là dữ liệu tĩnh: trả ngay ở đây, không làm phiền Durable Object
		const url = new URL(request.url), duong = url.pathname;
		const doc = request.method === "GET" || request.method === "HEAD";
		if (doc && duong === "/favicon.svg") return new Response(FAVICON, { headers: { "content-type": "image/svg+xml", "cache-control": "public, max-age=86400" } });
		if (doc && (duong === "/ban-do" || duong === "/ban-do/" || duong === "/map/")) return Response.redirect(url.origin + "/map" + url.search, 301);
		if (doc && duong === "/ban-do/ct.json") return Response.redirect(url.origin + "/map/ct.json", 301);
		if (doc && duong === "/map") {
			// no-transform: Cloudflare không chèn script đo lượt xem (CSP chặn nó, console báo lỗi)
			return new Response(BANDO_HTML, { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store, no-transform", "content-security-policy": CSP_BANDO, "x-content-type-options": "nosniff" } });
		}
		if (doc && duong === "/map/ct.json") {
			return new Response(CT_JSON, { headers: { "content-type": "application/json; charset=utf-8", "cache-control": "public, max-age=3600" } });
		}
		return env.MC.getByName("main").fetch(request);
	},
} satisfies ExportedHandler<Env>;

export class McServer extends DurableObject<Env> {
	private busy = false;
	private tunnels = 0;
	private phien = new SoPhien((dau) => this.closing || this.tunnels >= MAX_TUNNELS ? null : this.noiGame(dau));
	private coloDO: Promise<string> | null = null; // xem noiChay()
	private closing = false; // đang lưu để tắt: không nhận thêm người vào
	private dangTai?: ExecProcess; // lượt "Tải thế giới hiện tại" đang chạy
	private tatLuc = 0; // lần bấm Tắt gần nhất: ai đang đợi từ trước đó thì thôi, không bật lại
	private nho = new Map<string, { han: number; tra: Promise<Record<string, unknown>> }>(); // bản đồ công khai
	private luot = { han: 0, dem: new Map<string, number>() };

	constructor(ctx: DurableObjectState, env: Env) {
		super(ctx, env);
		const c = ctx.container;
		if (c?.running) {
			void ctx.blockConcurrencyWhile(() => c.setInactivityTimeout(KEEPALIVE_MS));
		}
	}

	// ---------- HTTP ----------
	async fetch(request: Request): Promise<Response> {
		const url = new URL(request.url);
		if (request.method === "GET" && url.pathname === "/") {
			return new Response(PANEL_HTML, {
				headers: {
					"content-type": "text/html; charset=utf-8",
					"cache-control": "no-store, no-transform",
					"content-security-policy": "default-src 'self'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; frame-ancestors 'none'",
				},
			});
		}
		if (url.pathname === "/play") return this.play(request);
		if (request.method === "GET" && url.pathname === "/api/status") {
			return json(await this.status());
		}
		if (url.pathname.startsWith("/bd/")) return this.banDoCongKhai(request, url);
		if (ADMIN_PATHS.includes(url.pathname)) {
			if (!(await this.authorized(request))) return json({ error: "sai khóa" }, 401);
			try {
				return await this.admin(request, url.pathname);
			} catch (e) {
				return json({ error: String(e instanceof Error ? e.message : e) }, 500);
			}
		}
		if (request.method === "POST" && ["/api/start", "/api/stop", "/api/save", "/api/restart"].includes(url.pathname)) {
			if (!(await this.authorized(request))) return json({ error: "sai khóa" }, 401);
			if (this.busy) return json({ error: "đang xử lý, thử lại sau vài giây" }, 409);
			this.busy = true;
			try {
				if (url.pathname === "/api/start") await this.wake();
				else if (url.pathname === "/api/stop") await this.shutdown("manual");
				else if (url.pathname === "/api/restart") {
					await this.shutdown("restart");
					await scheduler.wait(3000);
					await this.wake();
				} else await this.snapshot(true);
			} catch (e) {
				return json({ error: String(e instanceof Error ? e.message : e) }, 500);
			} finally {
				this.busy = false;
			}
			return json(await this.status());
		}
		return json({ error: "không tìm thấy" }, 404);
	}

	// ---------- Bản đồ cho bạn bè (không cần khoá) ----------
	/** Chỉ GET (trừ nút nạp thêm), luôn ép congKhai ở đây (mod coi thiếu cờ là quản trị), không đánh thức server, lỗi nội bộ không lộ ra ngoài. */
	private async banDoCongKhai(request: Request, url: URL): Promise<Response> {
		const viec = url.pathname.slice("/bd/".length), q = url.searchParams;
		if (viec === "nap") return this.napChoKhach(request, q);
		if (request.method !== "GET") return json({ error: "chỉ GET" }, 405);
		if (!Object.hasOwn(TUOI_BANDO, viec)) return json({ error: "không tìm thấy" }, 404);
		if (viec !== "status" && !this.ctx.container?.running) {
			// trang hướng dẫn vẫn xem được danh sách của lần server chạy gần nhất
			const cu = viec === "ds" ? await this.ctx.storage.get<Record<string, unknown>>("bandoDs") : undefined;
			return cu ? json({ ...cu, ngu: true }) : json({ error: "server đang tắt" }, 503);
		}
		let p: Record<string, unknown> | null = {};
		let tu = 0;
		if (viec === "quet") {
			// mod tự chọn tâm và bán kính; luôn lấy cả danh sách rồi cắt ở đây, bộ nhớ đệm không nở theo `tu`
			const chieu = q.get("chieu") ?? "", t = soNguyen(q.get("tu") ?? "0", 0, 6000);
			p = CHIEU.test(chieu) && t !== null ? { chieu } : null;
			tu = t ?? 0;
		} else if (viec !== "status") p = thamSoBanDo(viec, q);
		if (!p) return json({ error: "tham số bản đồ không hợp lệ" }, 400);

		const khoa = viec + JSON.stringify(p), now = Date.now();
		let muc = this.nho.get(khoa);
		if (!muc || muc.han < now) {
			if (viec !== "status" && !this.conLuot(viec === "o" ? "o" : "khac", request.headers.get("cf-connecting-ip") ?? "", now)) return json({ error: "hỏi dồn quá, chờ vài giây" }, 429);
			// nhớ cả lời hứa: nhiều người hỏi cùng lúc chỉ gọi server một lần
			const tra: Promise<Record<string, unknown>> = viec === "status"
				? this.metrics().then((m) => ({ ready: !!m?.healthy }))
				: this.bridge<Record<string, unknown>>(MOD_BANDO[viec]!, { ...p, congKhai: true }, 10_000);
			muc = { han: now + TUOI_BANDO[viec]!, tra };
			this.nho.delete(khoa);
			this.nho.set(khoa, muc);
			if (this.nho.size > NHO_BANDO) this.nho.delete(this.nho.keys().next().value!);
		}
		try {
			const data = await muc.tra;
			if (data.cho) this.nho.delete(khoa); // ô chưa tính xong: lần sau hỏi lại
			if (viec === "may") return json(mayChoBanDo(data, true));
			if (viec === "ds") await this.nhoDs(data, now);
			return json(viec === "quet" && Array.isArray(data.ds) ? { ...data, ds: data.ds.slice(tu) } : data);
		} catch {
			this.nho.delete(khoa);
			return json({ error: "chưa lấy được bản đồ, thử lại sau vài giây" }, 503);
		}
	}

	private lucDs = 0; // -1 = đã bỏ bản cất

	/** Cất danh sách cho lúc server tắt, thưa nhất 5 phút một lần. Chủ server tắt phần xem trước thì bỏ luôn bản cất. */
	private async nhoDs(data: Record<string, unknown>, now: number) {
		if (data.mo ? now - this.lucDs < 300_000 : this.lucDs < 0) return;
		if (data.mo && !(data.ct as unknown[] | undefined)?.length) return; // sổ chưa đọc xong: giữ bản cất cũ
		this.lucDs = data.mo ? now : -1;
		if (data.mo) await this.ctx.storage.put("bandoDs", { ...data, luc: now }).catch(() => {});
		else await this.ctx.storage.delete("bandoDs");
	}

	/** Người lạ bấm nạp thêm: không đánh thức server. Trần mỗi lô, giãn cách và gộp yêu cầu trùng nằm ở mod (cả server chung một lượt); ở đây chỉ chặn bấm dồn. */
	private async napChoKhach(request: Request, q: URLSearchParams): Promise<Response> {
		if (request.method !== "POST") return json({ error: "chỉ POST" }, 405);
		if (!this.ctx.container?.running) return json({ error: "Server đang tắt nên chưa quét được. Khi có người bật server thì bấm lại.", ngu: true }, 503);
		const p = thamSoNap(Object.fromEntries(q), true);
		if (!p) return json({ error: "tham số bản đồ không hợp lệ" }, 400);
		if (!this.conLuot("nap", request.headers.get("cf-connecting-ip") ?? "", Date.now())) return json({ error: "Bấm nhanh quá, chờ vài giây rồi bấm lại." }, 429);
		try {
			const tra = await this.bridge<Record<string, unknown>>(MOD_BANDO.nap!, { ...p, congKhai: true }, 10_000);
			if (tra.ok) for (const k of this.nho.keys()) if (k.startsWith("so")) this.nho.delete(k);
			return json(tra);
		} catch {
			return json({ error: "Server chưa trả lời, thử lại sau vài giây." }, 503);
		}
	}

	private conLuot(loai: keyof typeof LUOT, ip: string, now: number): boolean {
		if (now > this.luot.han) this.luot = { han: now + 10_000, dem: new Map() };
		const tang = (k: string) => {
			const n = (this.luot.dem.get(k) ?? 0) + 1;
			this.luot.dem.set(k, n);
			return n;
		};
		// người vượt trần riêng không được tính vào trần chung
		return tang(loai + " " + ip) <= LUOT[loai].ip && tang(loai) <= LUOT[loai].chung;
	}

	// ---------- Quản trị: nhật ký, lệnh, thành viên ----------
	private async read(cmd: string[]): Promise<string> {
		const c = this.ctx.container;
		if (!c?.running) throw new Error("server chưa chạy");
		const p = await c.exec(cmd, { stdout: "pipe", stderr: "combined", signal: AbortSignal.timeout(30_000) });
		return new TextDecoder().decode((await p.output()).stdout);
	}

	/** Gọi mod quản trị trong server (HTTP nội bộ, không mở ra Internet). */
	private async bridge<T = unknown>(path: string, body: unknown = {}, timeout = 25_000): Promise<T> {
		const c = this.ctx.container;
		if (!c?.running) throw new Error("server chưa chạy");
		const token = (await this.ctx.storage.get<string>("bridgeToken")) ?? "";
		let r: Response;
		try {
			r = await c.getTcpPort(BRIDGE_PORT).fetch("http://container" + path, {
				method: "POST",
				headers: { "x-bridge-token": token, "content-type": "application/json" },
				body: JSON.stringify(body),
				signal: AbortSignal.timeout(timeout),
			});
		} catch {
			throw new Error("server đang khởi động, thử lại sau vài giây");
		}
		// mod trong container còn là bản cũ (chưa khởi động lại sau khi đẩy bản) thì đường mới trả trang 404
		if (r.status === 404) throw new Error("Server đang chạy bản cũ, khởi động lại server để dùng mục này.");
		const out = (await r.json().catch(() => {
			throw new Error("Mod quản trị trả lời không đọc được, thử lại sau hoặc khởi động lại server.");
		})) as T & { error?: string };
		if (!r.ok) throw new Error(out.error ?? "lỗi mod quản trị");
		return out;
	}

	private async bridgeFile(what: string, size: number): Promise<ReadableStream> {
		const token = (await this.ctx.storage.get<string>("bridgeToken")) ?? "";
		const r = await this.ctx.container!.getTcpPort(BRIDGE_PORT).fetch("http://container/backup/file", {
			method: "POST", headers: { "x-bridge-token": token }, body: JSON.stringify({ what }),
		});
		if (!r.ok || !r.body) throw new Error("không đọc được bản lưu từ server");
		return r.body.pipeThrough(new FixedLengthStream(size)); // R2 cần biết trước độ dài
	}

	/** Lấy từ server nếu đang chạy, nếu không thì trả bản nhớ gần nhất. */
	private async remembered(path: string): Promise<Response> {
		try {
			const data = await this.bridge(path);
			await this.ctx.storage.put("cache:" + path, data);
			return json({ live: true, data });
		} catch (e) {
			const data = await this.ctx.storage.get("cache:" + path);
			if (data === undefined) throw e;
			return json({ live: false, data });
		}
	}

	private async admin(request: Request, path: string): Promise<Response> {
		const url = new URL(request.url);
		const body = request.method === "POST" && path !== "/api/backups" && path !== "/api/settings"
			? ((await request.json().catch(() => null)) as Record<string, unknown> | null)
			: null;
		const cmd = typeof body?.cmd === "string" ? body.cmd.replace(/^[\s/]+/, "") : "";
		switch (path) {
			case "/api/log": {
				const from = Number(url.searchParams.get("from") ?? -1);
				try {
					return json(await this.bridge("/log", { from: Number.isSafeInteger(from) ? from : -1, wait: from >= 0 ? 10_000 : 0 }));
				} catch {
					// mod chưa lên (đang khởi động): đọc thẳng tệp
					return json({ text: await this.read(["sh", "-c", "tail -n 250 /data/logs/latest.log 2>/dev/null"]), next: -1, reset: true });
				}
			}
			case "/api/logfile":
				return new Response(await this.read(["cat", "/data/logs/latest.log"]), {
					headers: { "content-type": "text/plain; charset=utf-8", "cache-control": "no-store" },
				});
			case "/api/members": return this.remembered("/members");
			case "/api/rules": return this.remembered("/rules");
			case "/api/mods": return this.remembered("/mods");
			case "/api/member": return json(await this.bridge("/member", { id: url.searchParams.get("id") ?? "" }));
			case "/api/stats": {
				const [m, sys] = await Promise.all([
					this.bridge<Record<string, unknown>>("/stats"),
					this.read(["sh", "-c", "cat /proc/loadavg; grep -E 'MemTotal|MemAvailable' /proc/meminfo"]),
				]);
				const mem = (n: string) => Number(new RegExp(n + ":\\s+(\\d+)").exec(sys)?.[1] ?? 0) / 1048576;
				return json({ ...m, load: Number(sys.split(" ")[0]), ramGB: +(mem("MemTotal") - mem("MemAvailable")).toFixed(1), ramTotalGB: +mem("MemTotal").toFixed(1), tunnels: this.tunnels });
			}
			case "/api/history": {
				if (request.method === "DELETE") await this.ctx.storage.delete("history");
				return json({ history: (await this.ctx.storage.get("history")) ?? [] });
			}
			case "/api/settings": {
				const current = await this.settings();
				if (request.method !== "POST") return json(current);
				const next = cleanSettings(await request.json().catch(() => null), current);
				await this.ctx.storage.put("settings", next);
				const live = [
					next.difficulty !== current.difficulty && "difficulty " + next.difficulty,
					next.keepInventory !== current.keepInventory && "gamerule keep_inventory " + next.keepInventory,
					next.gamemode !== current.gamemode && "defaultgamemode " + next.gamemode,
					next.whitelist !== current.whitelist && "whitelist " + (next.whitelist ? "on" : "off"),
					next.playerIdleTimeout !== current.playerIdleTimeout && "setidletimeout " + next.playerIdleTimeout,
				].filter((c): c is string => !!c);
				let hong = 0; // lệnh không tới được game
				if (this.ctx.container?.running) {
					const chat = chatShow(next);
					await this.bridge("/chat", { show: chat }).catch(() => { if (chat !== chatShow(current)) hong++; });
					for (const c of live) await this.bridge("/run", { cmd: c }).catch(() => hong++);
				}
				if (!hong) return json(next);
				// chưa lên hẳn lần nào: giá trị mới đợi lần bật sau; đã lên rồi mà không trả lời (lag) thì chỉ là chậm
				const daLen = ((await this.ctx.storage.get<number>("lastHealthy")) ?? 0) > ((await this.ctx.storage.get<number>("startedAt")) ?? 0) || !!(await this.metrics())?.healthy;
				return json(daLen ? { ...next, chamApDung: true } : { ...next, chuaApDung: true });
			}
			case "/api/backups": return this.backups(request);
			case "/api/kho": {
				if (request.method !== "GET") return json({ error: "chỉ GET" }, 405);
				const id = url.searchParams.get("id") ?? "";
				if (!UUID.test(id)) return json({ error: "mã người chơi không hợp lệ" }, 400);
				return json(await this.bridge("/kho", { id }));
			}
			case "/api/kho/chuyen": {
				if (request.method !== "POST") return json({ error: "chỉ POST" }, 405);
				if (this.busy || this.closing) return json({ ok: false, loi: DANG_LUU });
				const { tu, den, o, xp } = body ?? {};
				if (typeof tu !== "string" || typeof den !== "string" || !UUID.test(tu) || !UUID.test(den) || tu.toLowerCase() === den.toLowerCase()) return json({ error: "người cho và người nhận không hợp lệ" }, 400);
				if (typeof xp !== "boolean") return json({ error: "thiếu lựa chọn XP" }, 400);
				// o = null: mọi ngăn; danh sách rỗng chỉ có nghĩa khi chuyển riêng XP
				const ds = o === null ? null : Array.isArray(o) && o.length <= 80 && (o.length > 0 || xp) && o.every((x) => typeof x === "string" && O_KHO.test(x)) ? (o as string[]) : undefined;
				if (ds === undefined) return json({ error: "danh sách ô không hợp lệ" }, 400);
				const ten = await this.tenNguoi();
				return this.viecGhiSo(`chuyển kho ${ten(tu)} → ${ten(den)} (${ds ? ds.length + " ô" : "tất cả"}${xp ? ", kèm XP" : ""})`, "/kho/chuyen", { tu, den, o: ds, xp }, 60_000);
			}
			case "/api/kho/banluu":
				if (request.method !== "GET") return json({ error: "chỉ GET" }, 405);
				return json(await this.bridge("/kho/banluu"));
			case "/api/kho/hoantac": {
				if (request.method !== "POST") return json({ error: "chỉ POST" }, 405);
				if (this.busy || this.closing) return json({ ok: false, loi: DANG_LUU });
				const id = body?.id;
				if (typeof id !== "string" || !MA_BAN.test(id)) return json({ error: "mã lần chuyển không hợp lệ" }, 400);
				return this.viecGhiSo("hoàn tác chuyển kho " + id, "/kho/hoantac", { id }, 60_000);
			}
			case "/api/dotkich": {
				if (request.method === "GET") return json(await this.bridge("/dotkich", { viec: "trangthai" }));
				if (request.method !== "POST") return json({ error: "chỉ GET hoặc POST" }, 405);
				const viec = body?.viec;
				if (viec !== "batdau" && viec !== "xoa") return json({ error: "việc không hợp lệ" }, 400);
				return this.viecGhiSo(viec === "batdau" ? "thả raid" : "xoá raid", "/dotkich", { viec });
			}
			case "/api/bando":
			case "/api/bando/tam":
			case "/api/bando/o":
			case "/api/bando/nhiet":
			case "/api/bando/diem":
			case "/api/bando/so":
			case "/api/bando/ct":
			case "/api/bando/ds": {
				if (request.method !== "GET") return json({ error: "chỉ GET" }, 405);
				const viec = path.split("/")[3] ?? "quet";
				const p = thamSoBanDo(viec, url.searchParams);
				if (!p) return json({ error: viec === "quet" ? "vùng quét không hợp lệ (bán kính tối đa 8000)" : "tham số bản đồ không hợp lệ" }, 400);
				return json(await this.bridge(MOD_BANDO[viec]!, p));
			}
			case "/api/bando/nap": {
				if (request.method !== "POST") return json({ error: "chỉ POST" }, 405);
				const p = thamSoNap(body ?? {}, false);
				if (!p) return json({ error: "phạm vi nạp thêm không hợp lệ" }, 400);
				return json(await this.bridge(MOD_BANDO.nap!, p));
			}
			case "/api/bando/may":
				if (request.method !== "GET") return json({ error: "chỉ GET" }, 405);
				return json(mayChoBanDo(await this.bridge("/may", { viec: "ds" }), false));
			case "/api/may": {
				if (request.method === "GET") return json(await this.bridge("/may", { viec: "ds" }));
				if (request.method !== "POST") return json({ error: "chỉ GET hoặc POST" }, 405);
				const y = yeuCauMay(body);
				if (!y) return json({ error: "yêu cầu máy farm không hợp lệ" }, 400);
				if (y.than.viec === "thu") return json(await this.bridge("/may", y.than, 60_000));
				// dán hay gỡ giữa lúc chụp thì bản lưu dính nửa cái máy
				if ((y.than.viec === "dat" || y.than.viec === "go") && (this.busy || this.closing)) return json({ ok: false, loi: DANG_LUU });
				return this.viecGhiSo(y.nhan, "/may", y.than, 60_000);
			}
			case "/api/congtac": {
				// webhook: chỉ cho biết đã đặt secret chưa, không bao giờ trả giá trị
				if (request.method === "GET") return json({ ...(await this.bridge<Record<string, unknown>>("/congtac")), webhook: !!this.env.DISCORD_WEBHOOK });
				if (request.method !== "POST") return json({ error: "chỉ GET hoặc POST" }, 405);
				const { khoa, bat } = body ?? {};
				if (typeof khoa !== "string" || !/^[a-z0-9_.]{1,40}$/.test(khoa) || typeof bat !== "boolean") return json({ error: "công tắc không hợp lệ" }, 400);
				const tra = await this.viecGhiSo(`${bat ? "bật" : "tắt"} công tắc ${khoa}`, "/congtac", { khoa, bat });
				this.nho.clear(); // đổi luật bản đồ công khai thì không trả ô đã nhớ theo luật cũ
				if (khoa === "bandomo" || khoa === "napthem") {
					await this.ctx.storage.delete("bandoDs");
					this.lucDs = 0;
				}
				return tra;
			}
			case "/api/sodo": {
				if (request.method !== "GET") return json({ error: "chỉ GET" }, 405);
				if (!this.ctx.container?.running) return json({ error: "server đang tắt, bật server rồi mới đọc được sổ đo" }, 409);
				// sổ dài dần: chỉ lấy 8 MB cuối (dòng đầu có thể cụt, người đọc bỏ qua); chưa có sổ thì trả rỗng
				return new Response(await this.read(["sh", "-c", "f=/data/world/quantri/sodo.jsonl; [ ! -f $f ] || tail -c 8388608 $f"]), {
					headers: { "content-type": "application/x-ndjson; charset=utf-8", "cache-control": "no-store" },
				});
			}
			case "/api/check":
				if (cmd.length > 2000) return json({ error: "lệnh quá dài" }, 400);
				return json(await this.bridge("/check", { cmd, cursor: Number.isInteger(body?.cursor) ? body?.cursor : -1 }));
		}
		// /api/cmd
		if (request.method !== "POST") return json({ error: "chỉ POST" }, 405);
		if (!cmd || cmd.length > 2000 || /[\x00-\x1f]/.test(cmd)) return json({ error: "lệnh không hợp lệ" }, 400);
		// "stop" tắt game mà không lưu lên R2
		if (/(^|\srun\s+)(minecraft:)?stop(\s|$)/.test(cmd)) return json({ error: "dùng nút Tắt để lưu thế giới trước" }, 400);
		const silent = body?.silent === true;
		const out = await this.bridge<{ ok: boolean; output: string }>("/run", { cmd, silent });
		if (!silent) await this.ghiLichSu({ cmd: cmd.slice(0, 300), ok: out.ok });
		return json(out);
	}

	private async ghiLichSu(muc: { cmd: string; ok: boolean; trang?: boolean }): Promise<void> {
		const old = (await this.ctx.storage.get<unknown[]>("history")) ?? [];
		await this.ctx.storage.put("history", [{ at: Date.now(), ...muc }, ...old].slice(0, HISTORY));
	}

	/** Việc đổi dữ liệu game bằng nút trên trang (không phải lệnh gõ): gọi mod rồi ghi vào lịch sử. */
	private async viecGhiSo(nhan: string, path: string, body: unknown, timeout?: number): Promise<Response> {
		const out = await this.bridge<{ ok: boolean }>(path, body, timeout);
		await this.ghiLichSu({ cmd: nhan, ok: out.ok, trang: true });
		return json(out);
	}

	/** Đổi UUID ra tên để lịch sử dễ đọc (lấy từ danh sách thành viên đã nhớ). */
	private async tenNguoi(): Promise<(id: string) => string> {
		const nho = await this.ctx.storage.get<{ members?: { id: string; name?: string }[] }>("cache:/members");
		return (id) => nho?.members?.find((m) => m.id === id)?.name ?? id.slice(0, 8);
	}

	/** Mã sân bay nơi Durable Object đang chạy; không đổi khi nó còn sống nên hỏi được một lần là thôi. */
	private noiChay(): Promise<string> {
		return (this.coloDO ??= fetch("https://www.cloudflare.com/cdn-cgi/trace", { signal: AbortSignal.timeout(5000) })
			.then(async (r) => /^colo=([A-Z]{3})$/m.exec(await r.text())?.[1] ?? "?")
			.catch(() => {
				this.coloDO = null;
				return "?";
			}));
	}

	// ---------- Đường vào game: WebSocket của mod "duongham" <-> cổng Minecraft trong container ----------
	private async play(request: Request): Promise<Response> {
		if (request.headers.get("upgrade")?.toLowerCase() !== "websocket") return json({ error: "cần websocket" }, 426);
		const goi = new URL(request.url).searchParams.get("goi");
		if (goi === null) return baoCapNhat();
		if (goi !== "du") console.log("nguoi vao thieu mod:", goi.slice(0, 80));
		const c = this.ctx.container;
		if (!c) return json({ error: "không có container" }, 503);
		// kiểu 2: có thể là nối lại một phiên đang chơi, nên hai câu hỏi dưới đây để dành tới lúc mở phiên mới
		const kieu2 = (await this.settings()).noiLai && (request.headers.get("sec-websocket-protocol") ?? "").split(",").some((x) => x.trim() === KIEU);
		if (!kieu2 && this.closing) return json({ error: "server đang tắt" }, 503);
		if ((kieu2 ? this.phien.choChao : this.tunnels) >= MAX_TUNNELS) return json({ error: "quá nhiều kết nối" }, 429);
		// đo đường đi: người chơi vào Cloudflare ở sân bay nào, Durable Object đang chạy ở đâu (chỉ mã sân bay, không ghi IP);
		// nơi container chạy là dòng [vi-tri] trong log của server
		const coloNguoi = (request.cf as { colo?: string } | undefined)?.colo ?? "?";
		this.ctx.waitUntil(this.noiChay().then((d) => console.log(`[do-tre] nguoi vao colo=${coloNguoi} do=${d}`)));
		const [client, ws] = Object.values(new WebSocketPair()) as [WebSocket, WebSocket];
		ws.binaryType = "arraybuffer";
		ws.accept();
		if (kieu2) {
			this.phien.vao(ws);
			return new Response(null, { status: 101, webSocket: client, headers: { "sec-websocket-protocol": KIEU } });
		}
		// gói client cũ: một WebSocket là một phiên
		const dau: Dau = {
			send: (b) => ws.send(b),
			cho: async () => undefined,
			dong: () => { try { ws.close(1000); } catch { /* đã đóng */ } },
		};
		const noi = this.noiGame(dau);
		ws.addEventListener("message", (e) => {
			if (e.data instanceof ArrayBuffer) noi.nhan(new Uint8Array(e.data));
			else noi.dong();
		});
		ws.addEventListener("close", () => noi.dong());
		ws.addEventListener("error", () => noi.dong());
		return new Response(null, { status: 101, webSocket: client });
	}

	/** Phía game của một phiên: chờ server sẵn sàng, mở TCP tới container, chuyển byte hai chiều. */
	private noiGame(dau: Dau): Noi {
		this.tunnels++;
		let open = true;
		let writer: WritableStreamDefaultWriter<Uint8Array> | null = null;
		let socket: Socket | null = null;
		let waiting: Uint8Array[] = []; // phần client gửi trước khi server sẵn sàng
		let onData: (() => void) | null = null;
		const close = () => {
			if (!open) return;
			open = false;
			this.tunnels--;
			onData?.();
			dau.dong();
			socket?.close().catch(() => undefined);
		};
		this.ctx.waitUntil((async () => {
			try {
				if (!(await this.metrics())?.healthy) {
					const first = await this.greet(dau, () => waiting, (f) => { onData = f; }, () => open);
					if (!first) return close();
					waiting = [first];
				}
				if (!open) return; // client đã rớt trong lúc chờ: đừng mở nối TCP không ai đóng
				socket = this.ctx.container!.getTcpPort(GAME_PORT).connect("container:" + GAME_PORT);
				const w = socket.writable.getWriter();
				for (const b of waiting) await w.write(b);
				writer = w;
				waiting = [];
				const doc = docKhoi(socket.readable as ReadableStream<Uint8Array>);
				for (let b = await doc(); b && open; b = await doc()) {
					dau.send(b);
					await dau.cho();
				}
			} catch { /* mất kết nối */ }
			close();
		})());
		return {
			nhan: (b) => {
				if (!open) return;
				if (writer) writer.write(b).catch(close);
				else if (waiting.reduce((n, x) => n + x.length, b.length) > 65536) close();
				else {
					waiting.push(b);
					onData?.();
				}
			},
			dong: close,
		};
	}

	/**
	 * Server đang tắt hoặc đang bật. Người xem danh sách server nhận dòng trạng thái; người bấm vào chơi thì server được bật
	 * và họ được giữ ở màn hình đăng nhập (gửi gói hỏi định kỳ để game không báo hết giờ) cho tới khi vào được.
	 * Trả về đúng phần đăng nhập ban đầu của client để chuyển cho server.
	 */
	private async greet(ws: Pick<Dau, "send">, chunks: () => Uint8Array[], listen: (f: (() => void) | null) => void, isOpen: () => boolean): Promise<Uint8Array | null> {
		const all = () => concat(chunks());
		const packet = async (index: number): Promise<{ id: number; body: Uint8Array; end: number } | null> => {
			const until = Date.now() + 15_000;
			for (;;) {
				const p = packetAt(all(), index);
				if (p) return p;
				if (!isOpen() || Date.now() > until) return null;
				await Promise.race([new Promise<void>((r) => listen(r)), scheduler.wait(1000)]);
			}
		};
		const hello = await packet(0);
		if (!hello || hello.id !== 0) return null;
		const mode = hello.body[hello.body.length - 1];
		const set = await this.settings();
		if (mode === 1) {
			const proto = varint(hello.body, 0)?.[0] ?? 0;
			const on = !!this.ctx.container?.running;
			const text = on ? "Server đang bật, chờ khoảng 30 giây" : set.autoWake ? "Server đang ngủ. Bấm vào chơi để tự bật" : "Server đang tắt";
			if (!(await packet(1))) return null;
			const enc = new TextEncoder().encode(JSON.stringify({ version: { name: "26.4.1", protocol: proto }, players: { max: set.maxPlayers, online: 0 }, description: { text } }));
			ws.send(frame(concat([new Uint8Array([0]), putVarint(enc.length), enc])));
			const ping = await packet(2);
			if (ping) ws.send(frame(concat([new Uint8Array([1]), ping.body])));
			await scheduler.wait(200);
			return null;
		}
		const login = await packet(1);
		if (!login) return null;
		const first = all().slice(0, login.end);
		const channel = new TextEncoder().encode("duongham:cho");
		const batDau = Date.now(), until = batDau + 240_000;
		for (let n = 1; isOpen() && Date.now() < until; n++) {
			if (!this.ctx.container?.running && !this.busy) {
				if (this.tatLuc > batDau) {
					// gói ngắt kết nối lúc đăng nhập, để màn hình game ghi rõ lý do
					const chu = new TextEncoder().encode(JSON.stringify({ text: set.autoWake ? "Server đã tắt. Vào lại để bật." : "Server đã tắt." }));
					ws.send(frame(concat([new Uint8Array([0]), putVarint(chu.length), chu])));
					await scheduler.wait(200);
					return null;
				}
				if (!set.autoWake) return null;
				this.busy = true;
				console.log("có người vào, bật server");
				this.ctx.waitUntil(this.wake().catch((e) => console.error("tự bật lỗi:", e)).finally(() => { this.busy = false; }));
			}
			if (n % 5 === 1) ws.send(frame(concat([new Uint8Array([4]), putVarint(1_000_000 + n), putVarint(channel.length), channel])));
			await scheduler.wait(1500);
			if ((await this.metrics())?.healthy) {
				await scheduler.wait(1000); // chờ client trả lời xong gói hỏi cuối
				return isOpen() ? first : null;
			}
		}
		return null;
	}

	private async settings(): Promise<Settings> {
		const saved = (await this.ctx.storage.get<Record<string, unknown>>("settings")) ?? {};
		if ((await this.ctx.storage.get<number>("settingsVersion")) !== 2) {
			// v0.10: nhịp lưu mới và độ khó trung bình thay cho giá trị mặc định cũ
			delete saved.autosaveMinutes;
			delete saved.difficulty;
			await this.ctx.storage.put({ settings: saved, settingsVersion: 2 });
		}
		return cleanSettings(saved, DEFAULTS);
	}

	// ---------- Sao lưu ----------
	private async backups(request: Request): Promise<Response> {
		const url = new URL(request.url);
		const current = await this.ctx.storage.get<string>("backupKey2");
		if (request.method === "GET") {
			const key = url.searchParams.get("download");
			if (key === "now") {
				// thế giới đang chạy, đóng gói tại chỗ
				const c = this.ctx.container;
				if (!c?.running) return json({ error: "bật server để tải thế giới hiện tại" }, 409);
				if (this.dangTai) return json({ error: "đang có một lượt tải thế giới, đợi xong đã" }, 409);
				const p = (this.dangTai = await c.exec(["nice", "-n", "15", "bash", "-c", TAI_THE_GIOI], { stdout: "pipe", stderr: "ignore" }));
				const het = p.exitCode.catch(() => -1).finally(() => { if (this.dangTai === p) this.dangTai = undefined; });
				const doc = (p.stdout as ReadableStream<Uint8Array>).getReader();
				// thoát khác 0 thì luồng tải phải lỗi, không để trình duyệt tưởng đã xong
				const kiem = new ReadableStream<Uint8Array>({
					async pull(ra) {
						const { done, value } = await doc.read();
						if (!done) return ra.enqueue(value);
						const ma = await het;
						if (ma === 0) return ra.close();
						console.error("tải thế giới hỏng, mã", ma);
						ra.error(new Error("đóng gói thế giới không sạch"));
					},
					// trình duyệt bỏ ngang: dừng luôn, không để bản chép 2 GB nằm lại
					cancel() {
						p.kill(15);
						return doc.cancel();
					},
				});
				return new Response(kiem, { headers: { "content-type": "application/gzip", "cache-control": "no-store" } });
			}
			if (key) {
				const obj = BACKUP_KEY.test(key) && key.startsWith("world/") ? await this.env.WORLD.get(key) : null;
				if (!obj) return json({ error: "không thấy bản lưu" }, 404);
				return new Response(obj.body, { headers: { "content-type": "application/gzip", "cache-control": "no-store" } });
			}
			const old = (await this.env.WORLD.list({ prefix: "world/" })).objects.map((o) => ({ key: o.key, size: o.size, added: o.size, at: o.uploaded.getTime(), full: true }));
			const saved = (await this.ctx.storage.get<Saved[]>("saved")) ?? [];
			const inc = saved.map((x) => ({ key: manKey(x.id), size: x.size, added: x.added, at: x.at, full: false, ban: x.ban, pin: x.pin }));
			let stored = 0;
			let cursor: string | undefined;
			do {
				const page = await this.env.WORLD.list({ cursor });
				for (const o of page.objects) stored += o.size;
				cursor = page.truncated ? page.cursor : undefined;
			} while (cursor);
			return json({
				current, stored, suCo: await this.docSuCo(), note: (await this.ctx.storage.get("restoreNote")) ?? null, last: (await this.ctx.storage.get("lastSaveInfo")) ?? null,
				backups: [...inc, ...old].sort((a, b) => b.at - a.at),
			});
		}
		const body = (await request.json().catch(() => null)) as { action?: string; key?: string } | null;
		const key = body?.key ?? "";
		if (!BACKUP_KEY.test(key) || !(await this.env.WORLD.head(key))) return json({ error: "không thấy bản lưu" }, 404);
		if (body?.action === "restore") {
			if (this.ctx.container?.running) return json({ error: "tắt server trước khi khôi phục" }, 409);
			// bản đã bỏ khỏi danh sách có thể còn tệp chờ xoá trên R2: không cho chọn lại
			if (key.startsWith("inc/") && !((await this.ctx.storage.get<Saved[]>("saved")) ?? []).some((x) => manKey(x.id) === key)) return json({ error: "không thấy bản lưu" }, 404);
			await this.ctx.storage.put("backupKey2", key);
		} else if (body?.action === "delete") {
			if (key === current) return json({ error: "không xóa bản đang dùng" }, 409);
			if (key.startsWith("inc/")) await this.prune(key.slice(8, -3));
			else await this.env.WORLD.delete(key);
		} else return json({ error: "thao tác không hợp lệ" }, 400);
		return json({ ok: true });
	}

	private async authorized(request: Request): Promise<boolean> {
		const given = request.headers.get("x-admin-key") ?? "";
		const expected = this.env.ADMIN_KEY ?? "";
		if (!expected) return false;
		const enc = new TextEncoder();
		const [a, b] = await Promise.all([
			crypto.subtle.digest("SHA-256", enc.encode(given)),
			crypto.subtle.digest("SHA-256", enc.encode(expected)),
		]);
		// timingSafeEqual có ở runtime Workers nhưng chưa có trong bộ type
		return (crypto.subtle as unknown as { timingSafeEqual(a: ArrayBuffer, b: ArrayBuffer): boolean }).timingSafeEqual(a, b);
	}

	// ---------- Trạng thái ----------
	private async metrics(): Promise<{ healthy: boolean; players: number } | null> {
		const c = this.ctx.container;
		if (!c?.running) return null;
		try {
			const r = await c.getTcpPort(METRICS_PORT).fetch("http://container/metrics", {
				signal: AbortSignal.timeout(2000),
			});
			const t = await r.text();
			const players = Number(/minecraft_status_players_online_count\{[^}]*\}\s+(\d+)/.exec(t)?.[1] ?? NaN);
			const healthy = /minecraft_status_healthy\{[^}]*\}\s+1/.test(t);
			return { healthy, players: Number.isNaN(players) ? 0 : players };
		} catch {
			return null;
		}
	}

	private async status() {
		const c = this.ctx.container;
		const running = !!c?.running;
		const m = await this.metrics();
		const startedAt = (await this.ctx.storage.get<number>("startedAt")) ?? null;
		const so = await this.docSuCo();
		const x = (!m?.healthy && so.bat) || so.luu;
		return {
			running,
			ready: !!m?.healthy,
			players: m?.players ?? 0,
			startedAt: running ? startedAt : null,
			hasSave: !!(await this.ctx.storage.get("backupKey2")),
			lastSaveAt: (await this.ctx.storage.get<number>("savedAt")) ?? null,
			saving: this.busy,
			// đường công khai: chỉ mã ngắn, chữ lỗi chỉ trả ở /api/backups
			suCo: x ? { viec: x.viec, soLan: x.soLan, luc: x.luc, thuLai: x.thuLai, nghi: x.nghi } : null,
			address: this.env.PUBLIC_ADDRESS || null,
			ban: BAN,
		};
	}

	// ---------- Sự cố ----------
	private async docSuCo(): Promise<SoSuCo> {
		const x = await this.ctx.storage.get<SoSuCo | SuCo>("suCo");
		if (!x) return {};
		return "viec" in x ? { [x.viec]: x } : x; // dạng cũ chỉ có một ô
	}

	private async xoaSuCo(viec: SuCo["viec"]): Promise<void> {
		const so = await this.docSuCo();
		if (!so[viec]) return;
		delete so[viec];
		if (so.luu || so.bat) await this.ctx.storage.put("suCo", so);
		else await this.ctx.storage.delete("suCo");
	}

	private async ghiSuCo(viec: SuCo["viec"], loi: unknown, thuLai?: number, nghi?: boolean): Promise<void> {
		try {
			const so = await this.docSuCo(), truoc = so[viec];
			const chu = String(loi instanceof Error ? loi.message : loi).slice(0, 200);
			// nghỉ chờ không phải một lần thử mới: giữ số lần và lỗi thật của lần trước
			const moi: SuCo = { viec, luc: Date.now(), loi: nghi && truoc ? truoc.loi : chu, soLan: nghi ? (truoc?.soLan ?? 1) : (truoc?.soLan ?? 0) + 1, thuLai, nghi };
			await this.ctx.storage.put("suCo", { ...so, [viec]: moi });
		} catch (e) {
			console.error("không ghi được sự cố:", e); // chỉ để hiện cảnh báo, không được làm hỏng việc đang chạy
		}
	}

	/** Server đã lên lại, hoặc người quản trị bấm Tắt: cảnh báo bật lại hết ý nghĩa. Cảnh báo lưu thì chỉ lần lưu được mới xoá. */
	private async boSuCoBat(): Promise<void> {
		await this.xoaSuCo("bat");
	}

	// ---------- Vòng đời ----------
	private async wake(): Promise<void> {
		await this.ctx.storage.put("wanted", true);
		await this.start();
	}

	private async start(): Promise<void> {
		const c = this.ctx.container!;
		if (c.running) return;
		const env: Record<string, string> = {
			MEMORY: this.env.MEMORY,
			INIT_MEMORY: this.env.MEMORY,
			WAIT_RESTORE: "1",
			BRIDGE_TOKEN: crypto.randomUUID() + crypto.randomUUID(),
		};
		await this.ctx.storage.put("bridgeToken", env.BRIDGE_TOKEN);
		const set = await this.settings();
		Object.assign(env, {
			DIFFICULTY: set.difficulty,
			MAX_PLAYERS: String(set.maxPlayers),
			VIEW_DISTANCE: String(set.viewDistance),
			SIMULATION_DISTANCE: String(set.simulationDistance),
			MOTD: set.motd,
			ENABLE_WHITELIST: String(set.whitelist),
			ENFORCE_WHITELIST: String(set.whitelist),
			KEEP_INVENTORY: String(set.keepInventory),
			CHAT_SHOW: chatShow(set),
			BROADCAST_RCON_TO_OPS: "false",
			BROADCAST_CONSOLE_TO_OPS: "false",
			MODE: set.gamemode,
			FORCE_GAMEMODE: String(set.forceGamemode),
			ALLOW_FLIGHT: String(set.allowFlight),
			SPAWN_PROTECTION: String(set.spawnProtection),
			PLAYER_IDLE_TIMEOUT: String(set.playerIdleTimeout),
			ENTITY_BROADCAST_RANGE_PERCENTAGE: String(set.entityRange),
			NETWORK_COMPRESSION_THRESHOLD: String(set.compression),
			HIDE_ONLINE_PLAYERS: String(set.hideOnlinePlayers),
		});
		if (this.env.WHITELIST) env.WHITELIST = this.env.WHITELIST;
		if (this.env.OPS) env.OPS = this.env.OPS;
		if (this.env.DISCORD_WEBHOOK) env.DISCORD_WEBHOOK = this.env.DISCORD_WEBHOOK; // không log env
		if ((await this.ctx.storage.get("ban")) !== BAN) {
			// lần bật đầu của một bản mới: giữ riêng bản lưu của hai lần lên bản gần nhất để còn lùi lại được
			const current = await this.ctx.storage.get<string>("backupKey2");
			const saved = (await this.ctx.storage.get<Saved[]>("saved")) ?? [];
			const old = saved.filter((x) => x.ban).sort((a, b) => b.at - a.at)[0];
			for (const x of saved) {
				if (manKey(x.id) === current) x.ban = BAN;
				else if (x !== old) delete x.ban;
			}
			await this.ctx.storage.put({ saved, ban: BAN });
		}
		const reset = this.env.RESET_WORLD;
		await this.ctx.storage.delete("resetSent");
		if (reset && (await this.ctx.storage.get("resetDone")) !== reset) {
			// giữ mãi bản ngay trước khi làm mới, để lùi lại được dù đã quá hạn dọn
			const current = await this.ctx.storage.get<string>("backupKey2");
			const saved = (await this.ctx.storage.get<Saved[]>("saved")) ?? [];
			for (const x of saved) if (manKey(x.id) === current) x.pin = true;
			await this.ctx.storage.put({ saved, resetSent: reset });
			env.RESET_WORLD = reset;
		}

		c.start({
			image: c.images.base,
			entrypoint: ["/opt/entry.sh"],
			enableInternet: true, // chỉ để lấy khóa kiểm chữ ký của Mojang; không có mạng server vẫn lên
			instance: this.env.INSTANCE as "standard-3", // tên gói đọc từ wrangler.jsonc vars
			env,
		} as ContainerStartupOptions);
		await c.setInactivityTimeout(KEEPALIVE_MS);
		const now = Date.now();
		await this.ctx.storage.put({ startedAt: now, lastActive: now, lastSnapshotAt: now, restored: false });
		await this.ctx.storage.setAlarm(now + TICK_MS);
		this.ctx.waitUntil(
			c.monitor().catch((e: unknown) => console.error("container lỗi:", e)).then(async () => {
				// dừng ngoài ý muốn: báo thức ngay để bật lại từ bản lưu mới nhất
				if (await this.ctx.storage.get("wanted")) await this.ctx.storage.setAlarm(Date.now() + 2000);
			}),
		);
		try {
			await this.restore();
			// tính giờ khởi động từ lúc có thế giới, thời gian tải bản lưu không tính vào hạn chờ
			await this.ctx.storage.put({ restored: true, startedAt: Date.now() });
		} catch (e) {
			// Không cho server chạy với thế giới cũ rồi ghi đè bản lưu mới hơn
			await c.destroy("restore-failed");
			throw e;
		}
	}

	/** Chạy lệnh trong container, thử lại khi container còn đang được cấp phát. */
	private async execReady(cmd: string[]): Promise<void> {
		const c = this.ctx.container!;
		for (let i = 0; ; i++) {
			try {
				const p = await c.exec(cmd, { stdout: "ignore", stderr: "ignore" });
				if ((await p.exitCode) !== 0) throw new Error("lệnh thất bại: " + cmd[0]);
				return;
			} catch (e) {
				if (i >= 30) throw e;
				await scheduler.wait(2000);
			}
		}
	}

	private async restore(): Promise<void> {
		await this.execReady(["mkdir", "-p", "/data"]);
		const key = await this.ctx.storage.get<string>("backupKey2");
		await this.ctx.storage.delete("restoreNote");
		if (key?.startsWith("inc/")) {
			// Bản mới nhất hỏng thì lùi dần về bản trước đó, có ghi lại để hiện ở trang quản trị
			const list = ((await this.ctx.storage.get<Saved[]>("saved")) ?? []).sort((a, b) => b.at - a.at);
			const from = list.findIndex((x) => manKey(x.id) === key);
			// R2 chập chờn thì thử lại đúng bản đó trước. Không tự lùi qua mốc ghim (bản trước khi làm mới thế giới).
			const older: string[] = [];
			if (!list[from]?.pin) {
				for (const x of list.slice(from + 1, from + 4)) {
					if (x.pin) break;
					older.push(manKey(x.id));
				}
			}
			const tries = [key, key, key, ...older];
			for (let i = 0; ; i++) {
				try {
					await this.restoreIncremental(tries[i]!);
					if (tries[i] !== key) {
						await this.ctx.storage.put({ backupKey2: tries[i]!, restoreNote: `Bản lưu mới nhất đọc lỗi, đã dùng bản trước đó (${tries[i]})` });
					}
					break;
				} catch (e) {
					console.error("khôi phục lỗi:", tries[i], e);
					if (i + 1 >= tries.length) throw e;
					await this.execReady(["rm", "-rf", "/data/world"]);
					await scheduler.wait(3000);
				}
			}
		} else if (key) {
			const obj = await this.env.WORLD.get(key);
			if (!obj) throw new Error("không thấy bản lưu " + key);
			await this.pipeInto(["tar", "-xzf", "-", "-C", "/data"], async (w) => {
				await obj.body.pipeTo(w);
			});
		}
		await this.execReady(["touch", "/tmp/restore-done"]);
	}

	private async pipeInto(cmd: string[], feed: (stdin: WritableStream) => Promise<void>): Promise<void> {
		const p = await this.ctx.container!.exec(cmd, { stdin: "pipe", stdout: "ignore", stderr: "ignore" });
		try {
			await feed(p.stdin!);
		} catch (e) {
			// thiếu gói hay R2 lỗi giữa chừng: tiến trình giải nén còn ngồi chờ đầu vào, giết nó trước khi thử bản khác
			p.kill(9);
			await p.exitCode.catch(() => -1);
			throw e;
		}
		if ((await p.exitCode) !== 0) throw new Error("giải nén bản lưu thất bại");
	}

	private async restoreIncremental(key: string): Promise<void> {
		const man = await this.env.WORLD.get(key);
		if (!man) throw new Error("không thấy bản lưu " + key);
		const raw = new Uint8Array(await man.arrayBuffer());
		const text = await new Response(new Blob([raw]).stream().pipeThrough(new DecompressionStream("gzip"))).text();
		const packs = text.split("\n").filter((l) => l.startsWith("P ")).map((l) => l.split(" ")[1]!);
		await this.pipeInto(["sh", "-c", "exec java -cp /mods/the-darkness-*.jar quantri.Restore /data"], async (w) => {
			const head = new Uint8Array(8);
			new DataView(head.buffer).setBigUint64(0, BigInt(raw.length));
			const out = w.getWriter();
			await out.write(head);
			await out.write(raw);
			out.releaseLock();
			for (const name of packs) {
				const obj = await this.env.WORLD.get(packKey(name));
				if (!obj) throw new Error("thiếu gói " + name);
				await obj.body.pipeTo(w, { preventClose: true });
			}
			await w.close();
		});
	}

	/** Lệnh nội bộ (lưu thế giới...): chạy ẩn qua mod quản trị, không ai trong game thấy; mod lỗi thì dùng RCON. */
	private async game(cmd: string): Promise<void> {
		try {
			await this.bridge("/run", { cmd, silent: true }, 130_000);
		} catch (e) {
			console.error("mod quản trị lỗi, dùng RCON:", e);
			await this.rcon(cmd.split(" "));
		}
	}

	private async rcon(args: string[]): Promise<void> {
		const c = this.ctx.container;
		if (!c?.running) return;
		try {
			const p = await c.exec(["rcon-cli", ...args], {
				stdout: "ignore",
				stderr: "ignore",
				signal: AbortSignal.timeout(60_000),
			});
			await p.exitCode;
		} catch (e) {
			console.error("rcon lỗi:", args.join(" "), e);
		}
	}

	/**
	 * Lưu phần thay đổi lên R2. Thứ tự: gói khối mới → mục lục → đổi con trỏ, nên dừng ở bước nào thì bản trước vẫn nguyên vẹn.
	 * R2 tự kiểm mã băm SHA-256 của từng tệp khi nhận.
	 */
	private async snapshot(force = false): Promise<void> {
		if (!this.ctx.container?.running) throw new Error("server chưa chạy");
		if (!(await this.metrics())?.healthy) throw new Error("server đang khởi động, chưa lưu được");
		const id = new Date().toISOString().replace(/[:.]/g, "-");
		const before = (await this.ctx.storage.get<Saved[]>("saved")) ?? [];
		const p = await this.bridge<Prepared>("/backup/prepare", { id, stored: [...new Set(before.flatMap((x) => x.packs))] }, 900_000);
		let ok = false;
		let bo: string[] = []; // tệp đã đẩy mà chưa bản lưu nào ghi nhận: hỏng giữa chừng thì xoá, không thì nằm lại R2 mãi
		try {
			if (p.changed > 0 || force) {
				bo = [...p.goi.map((g) => packKey(g.ten)), manKey(id)];
				for (const [i, g] of p.goi.entries()) await this.env.WORLD.put(packKey(g.ten), await this.bridgeFile(String(i + 1), g.co), { sha256: g.sha256 });
				await this.env.WORLD.put(manKey(id), await this.bridgeFile("mucluc", p.manifestBytes), { sha256: p.manifestSha256 });
				const now = Date.now();
				const saved = (await this.ctx.storage.get<Saved[]>("saved")) ?? [];
				saved.push({ id, at: now, size: p.size, added: p.packBytes + p.manifestBytes, packs: p.packs });
				bo = [];
				await this.ctx.storage.put({ saved, backupKey2: manKey(id), savedAt: now, lastSaveInfo: { changed: p.changed, added: p.packBytes, stallMs: p.stallMs, ms: p.ms, full: p.full } });
				// đã lưu được thế giới mới thì mã này không chạy lại, kể cả khi khôi phục bản cũ
				const sent = await this.ctx.storage.get<string>("resetSent");
				if (sent) await this.ctx.storage.put("resetDone", sent);
				ok = true;
			}
		} finally {
			if (bo.length) await this.env.WORLD.delete(bo).catch((e) => console.error("dọn gói dở lỗi:", e));
			await this.bridge("/backup/commit", { id, ok }).catch((e) => console.error("commit lỗi:", e));
		}
		await this.ctx.storage.put("lastSnapshotAt", Date.now());
		await this.xoaSuCo("luu"); // tới đây là server đang chạy và lưu được
		if (ok) await this.prune().catch((e) => console.error("dọn bản lưu lỗi:", e));
		await this.remembered("/members").catch(() => null); // để xem được thành viên cả khi server tắt
	}

	/** Bỏ bản lưu quá hạn và những gói không còn bản nào dùng. */
	private async prune(drop?: string): Promise<void> {
		const all = (await this.ctx.storage.get<Saved[]>("saved")) ?? [];
		const current = await this.ctx.storage.get<string>("backupKey2");
		const days = (await this.settings()).keepDays;
		const good = new Set(keepSaved(all, days, Date.now()).map((x) => x.id));
		const keep = all.filter((x) => manKey(x.id) === current || (good.has(x.id) && x.id !== drop));
		// "xoaCho": tệp của bản đã bỏ mà chưa xoá xong (R2 lỗi, hay Worker bị thay giữa chừng)
		let cho = (await this.ctx.storage.get<string[]>("xoaCho")) ?? [];
		if (keep.length !== all.length) {
			const used = new Set(keep.flatMap((x) => x.packs));
			const gone = all.filter((x) => !keep.includes(x));
			const keys = [...gone.map((x) => manKey(x.id)), ...new Set(gone.flatMap((x) => x.packs).filter((n) => !used.has(n)).map(packKey))];
			cho = [...new Set([...cho, ...keys])];
			await this.ctx.storage.put({ saved: keep, xoaCho: cho }); // bỏ khỏi danh sách cùng lúc ghi việc xoá, xóa tệp sau
		}
		const dung = new Set(keep.flatMap((x) => [manKey(x.id), ...x.packs.map(packKey)]));
		cho = cho.filter((k) => !dung.has(k)); // tệp còn bản lưu nào dùng thì không bao giờ xoá
		await this.ctx.storage.put("xoaCho", cho); // ghi bản đã lọc: vòng dưới đọc lại từ đây
		while (cho.length) {
			const lo = cho.slice(0, 1000);
			await this.env.WORLD.delete(lo);
			const xong = new Set(lo);
			cho = ((await this.ctx.storage.get<string[]>("xoaCho")) ?? []).filter((k) => !xong.has(k) && !dung.has(k));
			await this.ctx.storage.put("xoaCho", cho);
		}
	}

	private async shutdown(reason: string): Promise<void> {
		const c = this.ctx.container;
		if (!c?.running) {
			if (reason === "manual") this.tatLuc = Date.now();
			// vừa sập, đang chờ bật lại: bấm Tắt là thôi hẳn, không tự bật nữa
			if (reason === "manual") {
				await this.ctx.storage.put("wanted", false);
				await this.ctx.storage.delete("revives");
				await this.ctx.storage.deleteAlarm();
				await this.boSuCoBat();
			}
			return;
		}
		console.log("tắt server:", reason);
		// Chưa lên hẳn lần nào thì chưa ai chơi: hủy luôn, giữ nguyên bản lưu cũ.
		// Đã từng lên mà lúc này không trả lời (đang lag) thì vẫn phải lưu.
		const startedAt = (await this.ctx.storage.get<number>("startedAt")) ?? 0;
		const wasUp = ((await this.ctx.storage.get<number>("lastHealthy")) ?? 0) > startedAt;
		this.closing = true;
		try {
			if (wasUp || (await this.metrics())?.healthy) {
				// Mời mọi người ra trước rồi mới lưu, nếu không phần chơi sau lúc chụp sẽ mất
				if ((await this.settings()).notifyStop) {
					await this.game("say Server sắp tắt sau 10 giây để lưu thế giới.");
					await scheduler.wait(10_000);
				}
				const back = reason === "drain" || reason === "restart";
				await this.game("kick @a " + (back ? "Server khởi động lại, vào lại sau khoảng 1 phút." : "Server đã lưu và tắt."));
				await this.snapshot(true); // lỗi lưu → ném ra, KHÔNG destroy để tránh mất thế giới
			}
			if (reason !== "drain") await this.ctx.storage.put("wanted", false);
			if (reason === "manual") this.tatLuc = Date.now(); // lưu xong mới tính là tắt: lưu hỏng thì server còn chạy, người đang đợi vẫn được đợi
			await c.destroy("shutdown:" + reason);
			if (reason === "manual") await this.boSuCoBat();
		} finally {
			this.closing = false;
		}
		await this.ctx.storage.deleteAlarm();
	}

	async alarm(): Promise<void> {
		const c = this.ctx.container;
		if (!c) return;
		if (!c.running) {
			if ((await this.ctx.storage.get("wanted")) && !this.busy) await this.revive();
			return;
		}
		await c.setInactivityTimeout(KEEPALIVE_MS);
		if (this.busy) {
			await this.ctx.storage.setAlarm(Date.now() + TICK_MS);
			return;
		}
		this.busy = true;
		let viec: SuCo["viec"] | undefined; // đang lưu hay đang bật, để ghi đúng sự cố khi hỏng
		try {
			const now = Date.now();
			const m = await this.metrics();
			const startedAt = (await this.ctx.storage.get<number>("startedAt")) ?? now;
			if (!m?.healthy) {
				const lastOk = Math.max(startedAt, (await this.ctx.storage.get<number>("lastHealthy")) ?? 0);
				if (now - lastOk > STARTUP_GRACE_MS) {
					console.error("server không phản hồi quá lâu, dựng lại từ bản lưu");
					await c.destroy("unhealthy");
				}
			} else {
				await this.ctx.storage.put("lastHealthy", now);
				await this.boSuCoBat();
				if (m.players > 0) await this.ctx.storage.put("lastActive", now);
				const h = await this.bridge<{ draining: boolean; bandoDs?: boolean }>("/health").catch(() => null);
				if (h?.bandoDs === false && this.lucDs >= 0) { // tắt công tắc bằng lệnh trong game: bỏ danh sách công trình đang cất
					await this.ctx.storage.delete("bandoDs");
					this.lucDs = -1;
				}
				if (h?.draining) {
					viec = "luu";
					await this.shutdown("drain");
					viec = "bat";
					await this.start();
					return;
				}
				const lastActive = (await this.ctx.storage.get<number>("lastActive")) ?? now;
				const set = await this.settings();
				if (set.idleHours > 0 && now - lastActive > set.idleHours * 3_600_000) {
					viec = "luu";
					await this.shutdown("idle");
					return;
				}
				const lastSnap = (await this.ctx.storage.get<number>("lastSnapshotAt")) ?? 0;
				// có người chơi (kể cả vừa rời đi): theo nhịp đã đặt; vắng người: mỗi giờ
				const due = lastActive > lastSnap ? set.autosaveMinutes * 60_000 : 3_600_000;
				if (set.autosave && now - lastSnap > due - TICK_MS / 2) {
					viec = "luu";
					await this.snapshot();
					viec = undefined;
				}
				const lastSay = (await this.ctx.storage.get<number>("lastAnnounce")) ?? 0;
				if (set.announceOn && set.announce && m.players > 0 && now - lastSay > set.announceMinutes * 60_000) {
					await this.ctx.storage.put("lastAnnounce", now);
					await this.game("say " + set.announce);
				}
			}
		} catch (e) {
			console.error("alarm lỗi:", e);
			if (viec) await this.ghiSuCo(viec, e);
		} finally {
			this.busy = false;
			if (await this.ctx.storage.get("wanted")) await this.ctx.storage.setAlarm(Date.now() + (c.running ? TICK_MS : 2000));
		}
	}

	/** Server dừng ngoài ý muốn: bật lại từ bản lưu mới nhất; hỏng liên tục thì giãn ra để khỏi tốn tiền. */
	private async revive(): Promise<void> {
		const now = Date.now();
		const past = ((await this.ctx.storage.get<number[]>("revives")) ?? []).filter((t) => now - t < 3_600_000);
		if (past.length >= 4) {
			console.error("bật lại quá nhiều lần trong 1 giờ, chờ 10 phút");
			await this.ctx.storage.put("revives", past.slice(1));
			await this.ctx.storage.setAlarm(now + 600_000);
			await this.ghiSuCo("bat", "bật lại quá nhiều lần trong 1 giờ", now + 600_000, true);
			return;
		}
		await this.ctx.storage.put("revives", [...past, now]);
		this.busy = true;
		try {
			console.log("server dừng ngoài ý muốn, đang bật lại");
			await this.start();
		} catch (e) {
			console.error("bật lại lỗi:", e);
			const thuLai = Date.now() + 30_000;
			await this.ctx.storage.setAlarm(thuLai);
			await this.ghiSuCo("bat", e, thuLai);
		} finally {
			this.busy = false;
		}
	}
}

/**
 * Đọc mỗi lần tới 64 KB. getReader() thường chỉ trả tối đa 4 KB, nên một đợt chunk vỡ thành hàng chục khung WebSocket.
 * Có bao nhiêu trả bấy nhiêu, không chờ gom thêm nên không cộng độ trễ.
 */
function docKhoi(s: ReadableStream<Uint8Array>): () => Promise<Uint8Array | null> {
	const CO = 65536;
	let r: ReadableStreamBYOBReader;
	try {
		r = s.getReader({ mode: "byob" });
	} catch { // luồng không cho đọc vào bộ đệm có sẵn: đọc như cũ
		const t = s.getReader();
		return async () => (await t.read()).value ?? null;
	}
	let dem = new ArrayBuffer(CO);
	return async () => {
		const { done, value } = await r.read(new Uint8Array(dem));
		if (done) return null;
		// không dùng lại vùng nhớ đã giao cho ws.send: khung nhỏ thì chép ra, khung lớn thì giao luôn rồi cấp vùng mới
		const nho = value.length * 2 <= CO;
		dem = nho ? value.buffer as ArrayBuffer : new ArrayBuffer(CO);
		return nho ? value.slice() : value;
	};
}

// ---------- Khung gói tin Minecraft (trước khi nén) ----------
function concat(parts: Uint8Array[]): Uint8Array {
	const out = new Uint8Array(parts.reduce((n, p) => n + p.length, 0));
	let at = 0;
	for (const p of parts) {
		out.set(p, at);
		at += p.length;
	}
	return out;
}
function varint(b: Uint8Array, at: number): [number, number] | null {
	let v = 0;
	for (let i = 0; i < 5; i++) {
		const x = b[at + i];
		if (x === undefined) return null;
		v |= (x & 0x7f) << (7 * i);
		if (!(x & 0x80)) return [v, at + i + 1];
	}
	throw new Error("varint hỏng");
}
function putVarint(n: number): Uint8Array {
	const out: number[] = [];
	for (; n > 0x7f; n >>>= 7) out.push((n & 0x7f) | 0x80);
	out.push(n);
	return new Uint8Array(out);
}
const frame = (body: Uint8Array) => concat([putVarint(body.length), body]);
/** Gói thứ `index` trong dòng byte, null nếu chưa nhận đủ. */
function packetAt(b: Uint8Array, index: number): { id: number; body: Uint8Array; end: number } | null {
	for (let at = 0, i = 0; ; i++) {
		const len = varint(b, at);
		if (!len || b.length < len[1] + len[0]) return null;
		at = len[1] + len[0];
		if (i < index) continue;
		const id = varint(b, len[1]);
		return id && { id: id[0], body: b.slice(id[1], at), end: at };
	}
}

function json(body: unknown, status = 200): Response {
	return new Response(JSON.stringify(body), {
		status,
		headers: { "content-type": "application/json", "cache-control": "no-store" },
	});
}

