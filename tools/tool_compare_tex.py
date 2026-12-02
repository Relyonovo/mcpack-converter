#!/usr/bin/env python3
# 对比两个版本客户端 jar 里 textures 的尺寸变化
import zipfile, struct, sys, collections

def texsize(zf, name):
    try:
        with zf.open(name) as f:
            head = f.read(33)
        if head[:8] != b'\x89PNG\r\n\x1a\n':
            return None
        w, h = struct.unpack('>II', head[16:24])
        return (w, h)
    except Exception:
        return None

def main(old_path, new_path):
    za = zipfile.ZipFile(old_path)
    zb = zipfile.ZipFile(new_path)
    ta = {n for n in za.namelist() if n.startswith('assets/minecraft/textures/') and n.lower().endswith('.png')}
    tb = {n for n in zb.namelist() if n.startswith('assets/minecraft/textures/') and n.lower().endswith('.png')}
    common = sorted(ta & tb)
    print(f"旧版纹理 {len(ta)}，新版纹理 {len(tb)}，共同 {len(common)}")
    print(f"仅旧版有 {len(ta - tb)}，仅新版有 {len(tb - ta)}")

    by_dir = collections.defaultdict(list)
    for n in common:
        sa = texsize(za, n)
        sb = texsize(zb, n)
        if sa is None or sb is None:
            continue
        if sa != sb:
            rel = n.replace('assets/minecraft/textures/', '')
            d = rel.split('/')[0] if '/' in rel else rel
            by_dir[d].append((rel, sa, sb))

    total = 0
    for d in sorted(by_dir):
        items = by_dir[d]
        total += len(items)
        print(f"\n[{d}] {len(items)} 个尺寸变化:")
        for rel, sa, sb in items[:40]:
            print(f"  {rel}: {sa[0]}x{sa[1]} -> {sb[0]}x{sb[1]}")
        if len(items) > 40:
            print(f"  ... 还有 {len(items) - 40} 个")
    print(f"\n合计尺寸变化: {total}")

    # 仅旧版有且在新版被删除的（按目录统计）
    removed = collections.Counter()
    for n in ta - tb:
        rel = n.replace('assets/minecraft/textures/', '')
        removed[rel.split('/')[0]] += 1
    print("\n旧版有、新版没有（按目录）:", dict(removed))

    added = collections.Counter()
    for n in tb - ta:
        rel = n.replace('assets/minecraft/textures/', '')
        added[rel.split('/')[0]] += 1
    print("新版新增（按目录）:", dict(added))

if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
