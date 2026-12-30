// Worker thử đường hầm trên máy: chạy đúng McServer của src/index.ts (play, noiGame, greet, cài đặt), chỉ thay container bằng một cổng TCP cục bộ.
//   /<cổng game>?goi=du           đường vào, ô noiLai bật        /workercu/<cổng>?goi=du    như Worker chưa bật noiLai
//   /quen/<cổng>  Durable Object khởi động lại    /tat/<cổng>  tắt ô noiLai    /ngu/<cổng>/<0|1>  server chưa sẵn sàng, đã sẵn sàng
import { connect } from "cloudflare:sockets";
import { McServer } from "../../src/index";

interface Env { MC: DurableObjectNamespace }
export default {
	fetch(r: Request, env: Env) {
		const u = new URL(r.url), p = u.pathname.split("/").slice(1), viec = p.length > 1 ? p.shift()! : "vao", cong = p[0]!;
		u.pathname = "/play";
		return env.MC.getByName(cong).fetch(new Request(u, r.headers.get("upgrade") ? { headers: [...r.headers, ["x-thu", viec + " " + cong]] } : { headers: { "x-thu": [viec, ...p].join(" ") } }));
	},
};

export class ThuHam extends (McServer as unknown as new (ctx: DurableObjectState, env: unknown) => { fetch(r: Request): Promise<Response> }) {
	private that: DurableObjectState;
	private cong = 0;
	private khoe = true;
	private daDat = false;
	constructor(ctx: DurableObjectState, env: unknown) {
		super(ctx, env);
		this.that = ctx;
		const container = { running: true, getTcpPort: () => ({ connect: () => connect("127.0.0.1:" + this.cong) }) };
		const gia = new Proxy(ctx, { get: (c, k) => {
			if (k === "container") return container;
			const v = Reflect.get(c, k, c) as unknown;
			return typeof v === "function" ? v.bind(c) : v;
		} });
		Object.defineProperty(this, "ctx", { value: gia });
		Object.assign(this, { metrics: async () => (this.khoe ? { healthy: true, players: 0 } : null), noiChay: async () => "?" });
	}
	async fetch(r: Request): Promise<Response> {
		const [viec, cong, so] = r.headers.get("x-thu")!.split(" ");
		this.cong = Number(cong);
		const dat = (noiLai: boolean) => { this.daDat = true; return this.that.storage.put({ settings: { noiLai, autoWake: false }, settingsVersion: 2 }); };
		if (viec === "quen") this.that.abort("thu khoi dong lai");
		if (viec === "tat") { await dat(false); return new Response("da tat"); }
		if (viec === "ngu") { this.khoe = so === "1"; return new Response("khoe " + this.khoe); }
		if (!this.daDat) await dat(viec !== "workercu");
		return super.fetch(r);
	}
}
