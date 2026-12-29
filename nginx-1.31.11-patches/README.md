# nginx 1.31.10 / 1.31.11 补丁取证存档（2026-12-29 批次）

本目录是取证与重做存档，**不是落地位置**。落地在 `docker/nginx/patches/`：
本批 7 条 CVE 中 1 条可达已入目录（CVE-2026-141128），1 条按防御性纳入（CVE-2026-141138，
当前无 `mp4;` 指令不可达，但 mp4 资源与用户上传面真实存在、前置只差一行），
另加 4 条无 CVE 编号但配置可达的 HTTP/3 修复；判定表、分叉评估与验证数据见
`docker/nginx/patches/README.md` 第五节。

- nginx 1.31.10（2026-11-23）1 条、1.31.11（2026-12-09）6 条，advisories 的 Vulnerable 区间都覆盖 1.29.2。
- OpenResty 1.29.x 已停止维护与 backport，**不会有 1.29.2.6**；截至 2026-12-29，
  OpenResty 最新版 1.31.9.1（2026-11-23）bundle 的仍是 nginx 1.31.9，**没有任何 OpenResty 版本包含这批修复**。
- diff 取自 GitHub nginx/nginx 的 `release-1.31.9...release-1.31.11`（30 个提交），
  经 api.github.com 以 `Accept: application/vnd.github.diff` 获取，未改动。

## 目录

- `upstream-1.31.11/`：26 个上游原始 diff（7 个 CVE 修复 + 19 个 Bugfix / 改进），全 LF。
- `rebased-1.29.2/`：需要重做到 OpenResty 1.29.2.5 自带 `bundle/nginx-1.29.2` 的补丁，本批只有
  `CVE-2026-141128-tls13-keepalive-handler.patch`（上游 12 个 hunk 中 4 个在 1.29.2 上 FAILED，
  1.29.2 的 12 个 saved handler 站点与上游一一对应但上下文不同，已按上游语义重生成精确 diff）。

| 文件 | 上游 commit | CVE | 落地 |
|---|---|---|---|
| CVE-2026-132779-ssl-early-data-cpu.patch | 2c84628229bd | CVE-2026-132779 | 否（无 `ssl_early_data`） |
| nginx-1.31.10-a12a232e6472-chain-writer-send-chain.patch | a12a232e6472 | — | 否（无后端 SSL） |
| CVE-2026-137663-subrequest-discard-body.patch | 0cc54fb8c92f | CVE-2026-137663 | 否（无子请求来源） |
| CVE-2026-141128-tls13-keepalive-handler.patch | 3a78ba90e976 | CVE-2026-141128 | **是**（重做版入 `docker/nginx/patches/`） |
| nginx-1.31.11-f0ea02a0f257-variables-suppress-warn.patch | f0ea02a0f257 | CVE-2026-141132 配套 | 否 |
| nginx-1.31.11-ab3bce2cf8fd-variables-unknown-headers.patch | ab3bce2cf8fd | CVE-2026-141132 配套 | 否 |
| CVE-2026-141132-underscores-in-headers.patch | f6f56c269c87 | CVE-2026-141132 | 否（无 fastcgi/scgi/uwsgi，未开 `underscores_in_headers`） |
| CVE-2026-141133-null-char-names.patch | 6e3fa7d03c63 | CVE-2026-141133 | 否（无 `$document_root`） |
| CVE-2026-141135-quic-ocsp-connection-reuse.patch | c8cc6dbf5e5b | CVE-2026-141135 | 否（`ssl_stapling off`，无 `ssl_ocsp`） |
| CVE-2026-141138-mp4-truncated-atom.patch | 2ca0dc15151a | CVE-2026-141138 | **是**（防御性：当前无 `mp4;` 指令不可达，但 mp4 资源与上传面存在、前置只差一行） |
| nginx-1.31.11-46ee78a0800a-http2-initial-window-size.patch | 46ee78a0800a | — | 否（仅协议一致性，且该处已分叉） |
| nginx-1.31.11-a364c8366b5b-send-chain-buffer-sizes.patch | a364c8366b5b | — | 否（防御性加固，无可达路径） |
| nginx-1.31.11-69b110d53ab9-test-full-name-empty-root.patch | 69b110d53ab9 | — | 否（`root` 全字面量） |
| nginx-1.31.11-d59c45e95365-empty-variable-root.patch | d59c45e95365 | — | 否（变量 alias 前缀非空） |
| nginx-1.31.11-75f572494059-quic-transport-param-ids.patch | 75f572494059 | — | **是**（`QUIC-2026-4`） |
| nginx-1.31.11-6d81cb7c629b-quic-handshake-error.patch | 6d81cb7c629b | — | 否（只影响回给客户端的错误码） |
| nginx-1.31.11-fa2a49a47d3f-quic-new-connection-id-zero-length.patch | fa2a49a47d3f | — | **是**（`QUIC-2026-1`） |
| nginx-1.31.11-ffb1810fd8ad-quic-zero-length-cid-paths.patch | ffb1810fd8ad | — | **是**（`QUIC-2026-2`） |
| nginx-1.31.11-c9486339df9d-quic-retired-path.patch | c9486339df9d | — | **是**（`QUIC-2026-3`） |
| nginx-1.31.11-e76b6746c92d-quic-backup-path-address.patch | e76b6746c92d | — | 否（问题出现在 1.31.0） |
| nginx-1.31.11-5856b2b3b687-resolver-empty-names.patch | 5856b2b3b687 | — | 否（resolver 无请求派生名字） |
| nginx-1.31.11-cae53f32b0d6-resolver-query-name-length.patch | cae53f32b0d6 | — | 否（同上） |
| nginx-1.31.11-2402d2f96d48-resolver-response-name-length.patch | 2402d2f96d48 | — | 否（同上） |
| nginx-1.31.11-9788bab51f3b-resolver-signed-overflow.patch | 9788bab51f3b | — | 否（同上） |
| nginx-1.31.11-0e0c6edd9059-ssl-negotiated-group-no-session.patch | 0e0c6edd9059 | — | 否（仅 OpenSSL < 3.5，镜像链 3.5.6） |
| nginx-1.31.11-dcc3bb25a44a-mail-auth-wait-shutdown-timeout.patch | dcc3bb25a44a | — | 否（无 mail 块） |

`release-1.31.9...release-1.31.11` 的 30 个提交里剩下 4 个是版本号与 RELEASE 标记提交（2e8440bcdc43、
8a3c777f74cf、6c42faed5ed3、e9b917e3736f），不含代码改动，未存档。

## 验证（2026-12-29，本机 Windows，GNU patch 2.7.6）

- 存量 7 条 + 新增 6 条按 Dockerfile 文件名序，在全新 `bundle/nginx-1.29.2` 副本上
  `patch -p1 -F0 --no-backup-if-mismatch` 全部 exit 0，零 fuzz（49975 与两条 QUIC 仅有行偏移）。
- 141128 重做版应用后与预期文件逐字节相同；最终树 12 处 handler 判定齐全，无 `.rej` / `.orig` 残留。
- 容器内编译、`nginx -V` 逐项比对、两套模板 `openresty -t`、TLS 1.3 keepalive 复用、br、HTTP/2、
  QUIC 监听的冒烟结果见 `docker/nginx/patches/README.md` 第五节。**HTTP/3 客户端冒烟未做**
  （本机 curl 不支持 `--http3`）。

## 来源

- https://nginx.org/en/security_advisories.html
- https://nginx.org/en/CHANGES
- https://github.com/nginx/nginx/compare/release-1.31.9...release-1.31.11
- https://openresty.org/en/download.html
- https://openresty.org/download/openresty-1.29.2.5.tar.gz （6507345 字节，bundle/nginx-1.29.2 为目录）
