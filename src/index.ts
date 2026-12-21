import { DurableObject } from "cloudflare:workers";

interface Env {
	MC: DurableObjectNamespace<McServer>;
	ADMIN_KEY: string; // secret: khóa bật/tắt server
	PLAYIT_SECRET?: string; // secret: khóa agent playit.gg
	INSTANCE: string;
	MEMORY: string;
	IDLE_MINUTES: string;
	WHITELIST: string;
	OPS: string;
	PUBLIC_ADDRESS: string;
}

const METRICS_PORT = 8080;
const TICK_MS = 30_000; // chu kỳ kiểm tra
const KEEPALIVE_MS = 5 * 60_000; // an toàn: DO im lặng 5 phút thì container tự tắt
const SNAPSHOT_EVERY_MS = 15 * 60_000; // lưu định kỳ khi có người chơi
const STARTUP_GRACE_MS = 15 * 60_000; // quá 15 phút chưa lên thì hủy để khỏi tốn tiền

export default {
	async fetch(request: Request, env: Env): Promise<Response> {
		return env.MC.getByName("main").fetch(request);
	},
} satisfies ExportedHandler<Env>;

export class McServer extends DurableObject<Env> {
	private busy = false;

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
				headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store" },
			});
		}
		if (request.method === "GET" && url.pathname === "/api/status") {
			return json(await this.status());
		}
		if (request.method === "POST" && ["/api/start", "/api/stop", "/api/save"].includes(url.pathname)) {
			if (!(await this.authorized(request))) return json({ error: "sai khóa" }, 401);
			if (this.busy) return json({ error: "đang xử lý, thử lại sau vài giây" }, 409);
			this.busy = true;
			try {
				if (url.pathname === "/api/start") await this.start();
				else if (url.pathname === "/api/stop") await this.shutdown("manual");
				else await this.snapshot();
			} catch (e) {
				return json({ error: String(e instanceof Error ? e.message : e) }, 500);
			} finally {
				this.busy = false;
			}
			return json(await this.status());
		}
		return json({ error: "không tìm thấy" }, 404);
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
		return {
			running,
			ready: !!m?.healthy,
			players: m?.players ?? 0,
			startedAt: running ? startedAt : null,
			hasSave: !!(await this.ctx.storage.get("snapshot")),
			lastSaveAt: (await this.ctx.storage.get<number>("lastSnapshotAt")) ?? null,
			address: this.env.PUBLIC_ADDRESS || null,
		};
	}

	// ---------- Vòng đời ----------
	private async start(): Promise<void> {
		const c = this.ctx.container!;
		if (c.running) return;
		const env: Record<string, string> = {
			MEMORY: this.env.MEMORY,
			INIT_MEMORY: this.env.MEMORY,
		};
		if (this.env.PLAYIT_SECRET) env.PLAYIT_SECRET = this.env.PLAYIT_SECRET;
		if (this.env.WHITELIST) env.WHITELIST = this.env.WHITELIST;
		if (this.env.OPS) env.OPS = this.env.OPS;

		const snap = await this.ctx.storage.get<any>("snapshot");
		const base = {
			entrypoint: ["/opt/entry.sh"],
			enableInternet: true, // cần để playit.gg mở đường ra ngoài
			instance: this.env.INSTANCE as "standard-3", // tên gói đọc từ wrangler.jsonc vars
			env,
		};
		c.start((snap ? { ...base, containerSnapshot: snap } : { ...base, image: c.images.base }) as ContainerStartupOptions);
		await c.setInactivityTimeout(KEEPALIVE_MS);
		const now = Date.now();
		await this.ctx.storage.put({ startedAt: now, lastActive: now, lastSnapshotAt: now });
		await this.ctx.storage.setAlarm(now + TICK_MS);
		this.ctx.waitUntil(
			c.monitor().catch((e: unknown) => console.error("container lỗi:", e)),
		);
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

	/** Lưu thế giới: tắt autosave → flush → chụp snapshot → bật lại. */
	private async snapshot(): Promise<void> {
		const c = this.ctx.container;
		if (!c?.running) throw new Error("server chưa chạy");
		await this.rcon(["save-off"]);
		try {
			await this.rcon(["save-all", "flush"]);
			const snap = await c.snapshotContainer({ name: `world-${new Date().toISOString().slice(0, 16)}` });
			await this.ctx.storage.put({ snapshot: snap, lastSnapshotAt: Date.now() });
		} finally {
			await this.rcon(["save-on"]);
		}
	}

	private async shutdown(reason: string): Promise<void> {
		const c = this.ctx.container;
		if (!c?.running) return;
		console.log("tắt server:", reason);
		await this.rcon(["say", "Server sap tat de luu the gioi."]);
		await this.snapshot(); // lỗi snapshot → ném ra, KHÔNG destroy để tránh mất thế giới
		await c.destroy("shutdown:" + reason);
		await this.ctx.storage.deleteAlarm();
	}

	async alarm(): Promise<void> {
		const c = this.ctx.container;
		if (!c?.running) return;
		await c.setInactivityTimeout(KEEPALIVE_MS);
		if (this.busy) {
			await this.ctx.storage.setAlarm(Date.now() + TICK_MS);
			return;
		}
		this.busy = true;
		try {
			const now = Date.now();
			const m = await this.metrics();
			const startedAt = (await this.ctx.storage.get<number>("startedAt")) ?? now;
			if (!m?.healthy) {
				if (now - startedAt > STARTUP_GRACE_MS) {
					console.error("server không lên sau 15 phút, hủy container");
					await c.destroy("startup-timeout");
					return;
				}
			} else {
				if (m.players > 0) await this.ctx.storage.put("lastActive", now);
				const lastActive = (await this.ctx.storage.get<number>("lastActive")) ?? now;
				const idleMs = Number(this.env.IDLE_MINUTES || 20) * 60_000;
				if (now - lastActive > idleMs) {
					await this.shutdown("idle");
					return;
				}
				const lastSnap = (await this.ctx.storage.get<number>("lastSnapshotAt")) ?? 0;
				if (m.players > 0 && now - lastSnap > SNAPSHOT_EVERY_MS) await this.snapshot();
			}
		} catch (e) {
			console.error("alarm lỗi:", e);
		} finally {
			this.busy = false;
		}
		if (c.running) await this.ctx.storage.setAlarm(Date.now() + TICK_MS);
	}
}

function json(body: unknown, status = 200): Response {
	return new Response(JSON.stringify(body), {
		status,
		headers: { "content-type": "application/json", "cache-control": "no-store" },
	});
}

const PANEL_HTML = `<!doctype html><html lang="vi"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Server Minecraft</title>
<style>
:root{color-scheme:dark}body{font:16px system-ui;background:#0e1116;color:#e6edf3;max-width:520px;margin:8vh auto;padding:0 20px}
h1{font-size:22px}.card{background:#161b22;border:1px solid #30363d;border-radius:12px;padding:18px;margin:14px 0}
.dot{display:inline-block;width:10px;height:10px;border-radius:50%;background:#6e7681;margin-right:8px}
.on{background:#3fb950}.wait{background:#d29922}button{font:inherit;padding:10px 18px;border-radius:8px;border:0;margin-right:8px;cursor:pointer}
#go{background:#238636;color:#fff}#stop{background:#da3633;color:#fff}#save{background:#30363d;color:#e6edf3}small{color:#8b949e}
</style>
<h1>Server Minecraft</h1>
<div class="card"><div><span class="dot" id="dot"></span><b id="state">...</b></div>
<div style="margin-top:8px">Người chơi: <b id="players">0</b></div>
<div>Địa chỉ vào: <b id="addr">—</b></div><small id="note"></small></div>
<div class="card"><button id="go">Bật server</button><button id="save">Lưu ngay</button><button id="stop">Tắt</button>
<div><small>Cần khóa quản trị. Server tự tắt khi không ai chơi, thế giới được lưu lại.</small></div></div>
<script>
const $=id=>document.getElementById(id);
const key=()=>{let k=localStorage.getItem('mckey');if(!k){k=prompt('Khóa quản trị:')||'';if(k)localStorage.setItem('mckey',k)}return k};
async function refresh(){try{const s=await (await fetch('/api/status')).json();
$('dot').className='dot '+(s.ready?'on':s.running?'wait':'');
$('state').textContent=s.ready?'Đang chạy':s.running?'Đang khởi động (1–3 phút)…':'Đã tắt';
$('players').textContent=s.players;$('addr').textContent=s.address||'(chưa đặt)';
$('note').textContent=s.hasSave?'Đã có bản lưu thế giới.':'Chưa có bản lưu: lần bật đầu sẽ tạo thế giới mới.'}catch(e){}}
async function act(p){const r=await fetch('/api/'+p,{method:'POST',headers:{'x-admin-key':key()}});
if(r.status===401){localStorage.removeItem('mckey');alert('Sai khóa')}else if(!r.ok){alert((await r.json()).error)}refresh()}
$('go').onclick=()=>act('start');$('stop').onclick=()=>confirm('Tắt và lưu thế giới?')&&act('stop');$('save').onclick=()=>act('save');
refresh();setInterval(refresh,5000);
</script></html>`;
