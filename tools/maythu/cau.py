# cầu nối trong máy thử: mod duongham (ws thường, 127.0.0.1:8766) -> Worker máy thử (TLS, kèm khoá) -> relay trong máy chạy server
import asyncio, ssl, sys
KHOA = open("/opt/khoa").read().strip(); MAY = sys.argv[1]; H = "your-test-worker-3.your-subdomain.workers.dev.invalid"
async def chuyen(r, w):
    try:
        while d := await r.read(65536): w.write(d); await w.drain()
    except Exception: pass
    finally: w.close()
async def nhan(r, w):
    d = (await r.readuntil(b"\r\n\r\n")).decode().split("\r\n")
    dau = [f"GET /{MAY}/cong/8765/play HTTP/1.1", f"Host: {H}", f"x-thu-key: {KHOA}"] + [x for x in d[1:] if x and not x.lower().startswith("host:")]
    r2, w2 = await asyncio.open_connection(H, 443, ssl=ssl.create_default_context(), server_hostname=H)
    w2.write(("\r\n".join(dau) + "\r\n\r\n").encode()); await w2.drain()
    await asyncio.gather(chuyen(r, w2), chuyen(r2, w))
async def main():
    s = await asyncio.start_server(nhan, "127.0.0.1", 8766)
    async with s: await s.serve_forever()
asyncio.run(main())
