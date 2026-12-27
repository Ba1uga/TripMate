"""用同一台 Chrome 比较 HTML 基准与 Vue 页面；依赖 playwright、Pillow。"""
import argparse
from io import BytesIO
from pathlib import Path

from PIL import Image, ImageChops
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'target' / 'visual'
SIZES = [(1440, 900), (768, 1024), (390, 844)]


def capture(browser, url, w, h, reference=False):
    page = browser.new_page(viewport={'width': w, 'height': h}, device_scale_factor=1)
    page.set_default_timeout(4000)
    if not reference:
        page.route('**/api/v1/auth/code/send', lambda route: route.fulfill(
            status=200, content_type='application/json', body='{"code":0,"message":"ok","data":null}'
        ))
    page.goto(url)
    page.locator('#authForm').wait_for()
    page.evaluate('document.fonts.ready')
    shots = {}

    def snap(name):
        page.mouse.move(0, 0)
        page.evaluate('window.scrollTo(0,0)')
        page.wait_for_timeout(210)  # 等待原稿中的 180ms 焦点过渡结束
        data = page.screenshot(full_page=True, caret='hide')
        shots[name] = Image.open(BytesIO(data)).convert('RGB')
        if reference and name == 'password':
            print(w, page.evaluate('''() => ['.auth-shell','.art-side','.scene','.form','h1','.field','.submit'].map(s=>{
              const el=document.querySelector(s), c=getComputedStyle(el);
              return [s,c.width,c.height,c.fontSize,c.fontWeight,c.backgroundColor,c.transition]})'''))
            if w in (1440, 390):
                (ROOT / 'docs/design-references').mkdir(parents=True, exist_ok=True)
                (ROOT / f'docs/design-references/auth-{w}.png').write_bytes(data)

    page.mouse.wheel(0, 700)
    snap('password')
    page.locator('#submit').hover()
    page.wait_for_timeout(180)
    assert page.locator('#submit').evaluate('e=>getComputedStyle(e).backgroundColor') == 'rgb(33, 123, 93)'
    page.locator('#remember').check()
    snap('remember')
    page.locator('#keepSession').check()
    page.locator('[data-eye="password"]').click()
    assert page.locator('#password').get_attribute('type') == 'text'
    snap('show')
    page.locator('#submit').click()
    assert page.locator('#status').inner_text() == '请先输入手机号或邮箱。'
    snap('error')
    for key in ['fb', 'google']:
        page.locator('.' + key).click()
        assert '第三方登录尚未接入' in page.locator('#status').inner_text()
    page.locator('[data-mode="code"]').click()
    snap('code')
    page.locator('[data-send]').click()
    assert page.locator('#account').evaluate('e=>e===document.activeElement')
    page.locator('[data-switch="signup"]').click()
    snap('signup')
    for key in ['服务条款', '隐私政策']:
        page.locator(f'[data-legal="{key}"]').click()
        assert page.locator('#status').inner_text() == key + '页面尚未接入。'
    snap('legal')
    page.locator('[data-switch="password"]').click()
    page.locator('#forgot').click()
    snap('reset')
    page.locator('#account').fill('example@example.org')
    page.locator('#submit').click()
    snap('missing-code')
    page.close()
    return shots


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('html', type=Path)
    parser.add_argument('url', nargs='?', help='省略仅采集原稿')
    args = parser.parse_args()
    OUT.mkdir(parents=True, exist_ok=True)
    failures = []
    with sync_playwright() as p:
        browser = p.chromium.launch(channel='chrome')
        for w, h in SIZES:
            expected = capture(browser, args.html.resolve().as_uri(), w, h, True)
            if not args.url:
                continue
            actual = capture(browser, args.url, w, h)
            for state, original in expected.items():
                name = f'{w}-{state}'
                candidate = actual[state]
                candidate.save(OUT / f'{name}.png')
                diff = ImageChops.difference(original, candidate)
                changed = sum(1 for pixel in diff.getdata() if pixel != (0, 0, 0))
                print(name, original.size, candidate.size, changed, diff.getbbox())
                if changed > 200 or original.size != candidate.size:
                    failures.append(name)
                    original.save(OUT / f'{name}-expected.png')
                    diff.save(OUT / f'{name}-diff.png')
        browser.close()
    if failures:
        raise SystemExit('存在像素或尺寸差异: ' + ', '.join(failures))


if __name__ == '__main__':
    main()
