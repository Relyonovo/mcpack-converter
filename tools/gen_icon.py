import zlib, struct, math, random

W = H = 48
TRANSPARENT = (0, 0, 0, 0)

def write_png(path, w, h, pixels):
    raw = b''
    for row in pixels:
        raw += b'\x00' + b''.join(bytes(px) for px in row)
    def chunk(t, d):
        c = struct.pack('>I', len(d)) + t + d
        c += struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)
        return c
    png = b'\x89PNG\r\n\x1a\n'
    png += chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0))
    png += chunk(b'IDAT', zlib.compress(raw, 9))
    png += chunk(b'IEND', b'')
    open(path, 'wb').write(png)

def round_rect(img, x0, y0, x1, y1, rad, color):
    for y in range(y0, y1):
        for x in range(x0, x1):
            dx = dy = 0
            if x < x0 + rad: dx = x0 + rad - x
            elif x > x1 - 1 - rad: dx = x - (x1 - 1 - rad)
            if y < y0 + rad: dy = y0 + rad - y
            elif y > y1 - 1 - rad: dy = y - (y1 - 1 - rad)
            if dx*dx + dy*dy <= rad*rad:
                img[y][x] = color

def circle(img, cx, cy, r, color):
    for y in range(int(cy-r)-1, int(cy+r)+2):
        for x in range(int(cx-r)-1, int(cx+r)+2):
            if 0 <= x < W and 0 <= y < H:
                if (x-cx)**2 + (y-cy)**2 <= r*r:
                    img[y][x] = color

def main():
    random.seed(11)
    img = [[TRANSPARENT for _ in range(W)] for _ in range(H)]

    # 圆角背景（草绿）
    round_rect(img, 0, 0, 48, 48, 12, (52, 106, 60, 255))
    # 竖向渐变，顶部略亮
    for y in range(0, 48):
        t = y / 47.0
        col = (int(60 - 10 * t), int(122 - 20 * t), int(70 - 12 * t), 255)
        for x in range(0, 48):
            if img[y][x][3]:
                img[y][x] = col

    # 草方块 22x22
    bx0, by0, bx1, by1 = 10, 9, 33, 32
    for y in range(by0, by1):
        for x in range(bx0, bx1):
            if y < by0 + 6:
                c = (124, 179, 66, 255)
                if random.random() < 0.2: c = (104, 159, 56, 255)
            else:
                r = random.random()
                c = (141, 110, 99, 255)
                if r < 0.14: c = (109, 76, 65, 255)
                elif r < 0.2: c = (161, 136, 127, 255)
            if x == bx0 or x == bx1-1 or y == by0 or y == by1-1:
                c = (40, 60, 40, 255) if y < by0 + 6 else (52, 38, 32, 255)
            img[y][x] = c

    # 右下角白圆角标
    circle(img, 35, 35, 9.5, (255, 255, 255, 255))

    arrow = (46, 125, 50, 255)
    # 上箭头（向右）
    for x in range(29, 39):
        for y in (31, 32):
            img[y][x] = arrow
    for i in range(3):
        for j in range(-i, i + 1):
            x = 39 + i
            y = 31 + j
            if 0 <= x < W and 0 <= y < H:
                img[y][x] = arrow
    # 下箭头（向左）
    for x in range(32, 42):
        for y in (37, 38):
            img[y][x] = arrow
    for i in range(3):
        for j in range(-i, i + 1):
            x = 31 - i
            y = 38 + j
            if 0 <= x < W and 0 <= y < H:
                img[y][x] = arrow

    write_png('icon-48.png', W, H, img)
    print('ok')

main()
