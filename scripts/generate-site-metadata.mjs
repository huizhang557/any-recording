#!/usr/bin/env node

import fs from 'node:fs';
import path from 'node:path';
import process from 'node:process';

const args = process.argv.slice(2);
const fallbackIndex = args.indexOf('--fallback');

const FALLBACK_METADATA = {
  version: 'v1.6.0',
  tagName: 'v1.6.0',
  name: 'v1.6.0',
  title: 'v1.6.0',
  date: '2026年12月30日',
  publishedAt: '2026-12-30T00:00:00Z',
  apkSize: '38.9 MB',
  downloadUrl: 'https://github.com/huizhang557/any-recording/releases/latest',
  releaseUrl: 'https://github.com/huizhang557/any-recording/releases/latest',
  body: '',
  notes: '',
};

function usage() {
  console.error('用法：node scripts/generate-site-metadata.mjs <release.json> <version.json>');
  console.error('或：node scripts/generate-site-metadata.mjs --fallback <version.json>');
}

function writeMetadata(outputPath, metadata) {
  fs.mkdirSync(path.dirname(path.resolve(outputPath)), { recursive: true });
  fs.writeFileSync(outputPath, `${JSON.stringify(metadata, null, 2)}\n`, 'utf8');
  console.log(`已生成 ${outputPath}（${metadata.version}，APK ${metadata.apkSize}）`);
}

if (fallbackIndex !== -1) {
  const outputPath = args[fallbackIndex + 1];
  if (!outputPath || args.length !== 2) {
    usage();
    process.exit(2);
  }
  writeMetadata(outputPath, FALLBACK_METADATA);
  process.exit(0);
}

const [inputPath, outputPath] = args;
if (!inputPath || !outputPath || args.length !== 2) {
  usage();
  process.exit(2);
}

function readJson(filePath) {
  try {
    return JSON.parse(fs.readFileSync(filePath, 'utf8'));
  } catch (error) {
    throw new Error(`无法读取或解析 Release JSON：${filePath} (${error.message})`);
  }
}

function firstString(...values) {
  return values.find((value) => typeof value === 'string' && value.trim())?.trim() ?? '';
}

function formatSize(bytes) {
  const value = Number(bytes);
  if (!Number.isFinite(value) || value <= 0) return '未知';
  return `${(value / 1000000).toFixed(1)} MB`;
}

function selectApk(assets) {
  const apkAssets = (Array.isArray(assets) ? assets : []).filter((asset) =>
    asset && typeof asset.name === 'string' && /\.apk$/i.test(asset.name),
  );
  const preferredNames = ['app-release.apk', 'app-release-unsigned.apk', 'app-debug.apk'];
  return preferredNames.map((name) => apkAssets.find((asset) => asset.name === name)).find(Boolean) ?? apkAssets[0] ?? null;
}

const release = readJson(inputPath);
if (!release || typeof release !== 'object' || Array.isArray(release) || !firstString(release.tag_name, release.name)) {
  throw new Error('Release JSON 不是有效的 Release 对象');
}

const apk = selectApk(release.assets);
const releaseUrl = firstString(release.html_url, FALLBACK_METADATA.releaseUrl);
const publishedAt = firstString(release.published_at, release.created_at);
const metadata = {
  version: firstString(release.tag_name, release.name, '未知'),
  tagName: firstString(release.tag_name, '未知'),
  name: firstString(release.name, release.tag_name, 'GitHub Release'),
  title: firstString(release.name, release.tag_name, 'GitHub Release'),
  date: publishedAt,
  publishedAt,
  apkSize: apk ? formatSize(apk.size) : '未知',
  downloadUrl: firstString(apk?.browser_download_url, releaseUrl),
  releaseUrl,
  body: typeof release.body === 'string' ? release.body : '',
  notes: typeof release.body === 'string' ? release.body : '',
};

writeMetadata(outputPath, metadata);
