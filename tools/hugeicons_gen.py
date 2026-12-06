# Generates app/src/main/java/app/lootchime/ui/components/HugeIcons.kt from Hugeicons' free set
# (npm @hugeicons/core-free-icons, MIT). Usage: python3 tools/hugeicons_gen.py <package>/dist/esm
# Builds every HugeIcons.X the code references; to add an icon, use HugeIcons.<Name> and rerun.
import re, sys, os, glob
ESM = sys.argv[1]
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'java', 'app', 'lootchime')
MAP = {
 'Computer':'Computer','Close':'Cancel01','Storefront':'Store01','Search':'Search01','OpenInNew':'LinkSquare02',
 'ArrowBack':'ArrowLeft01','ThumbUp':'ThumbsUp','SportsEsports':'GameController03','SearchOff':'SearchRemove',
 'PhoneAndroid':'SmartPhone01','NotificationAdd':'BellPlus','HourglassBottom':'Hourglass','ArrowDropDown':'ArrowDown01',
 'WebAsset':'Browser','VisibilityOff':'ViewOff','Schedule':'Clock01','Public':'Globe02','OpenInBrowser':'Browser',
 'Info':'InformationCircle','CloudOff':'CloudOff','CloudDownload':'CloudDownload','Check':'Tick02',
 'CalendarMonth':'Calendar03','CheckCircle':'CheckmarkCircle02','TrendingDown':'ChartDecrease','ArrowForward':'ArrowRight01',
 'VolunteerActivism':'HandHeart','Visibility':'View','Videocam':'Video01','Upcoming':'CalendarClock','Today':'Calendar01',
 'Timer':'Timer02','ThumbDown':'ThumbsDown','Share':'Share08','Settings':'Settings01','Science':'Labs','Savings':'PiggyBank',
 'RocketLaunch':'Rocket01','RemoveDone':'TaskRemove01','Redeem':'Gift','RateReview':'MessageEdit01','QuestionMark':'HelpCircle',
 'PlayCircle':'PlayCircle','Percent':'Discount','OndemandVideo':'Tv01','NotificationsNone':'Notification01',
 'NotificationsActive':'Notification03','Notifications':'Notification01','LocalOffer':'Tag01','Link':'Link01','LaptopMac':'Laptop',
 'Groups':'UserGroup','Explore':'Compass01','EventAvailable':'CalendarCheckIn01','DesktopWindows':'Computer','Delete':'Delete02',
 'CurrencyExchange':'MoneyExchange01','Category':'GridView','Campaign':'Megaphone01','Business':'Building03','Bookmarks':'Bookmark02',
 'Alarm':'AlarmClock','PlayArrow':'Play','MoreVert':'MoreVertical','Add':'Add01','Sort':'Sorting01',
}
ICON_REF = re.compile(r'Icons\.(?:AutoMirrored\.)?(?:Outlined|Filled|Rounded|Default)\.([A-Za-z0-9]+)')
files = [f for f in glob.glob(ROOT+'/**/*.kt', recursive=True)]
used = set()
for f in files:
    used |= set(ICON_REF.findall(open(f).read()))
missing = used - MAP.keys()
assert not missing, missing
# Names already in use as HugeIcons.X (after an earlier run), plus anything still to swap.
HUGE_REF = re.compile(r'HugeIcons\.([A-Za-z0-9]+)')
names = set(MAP[u] for u in used)
for f in files:
    if f.endswith('/HugeIcons.kt'): continue
    names |= set(HUGE_REF.findall(open(f).read()))

def num(v): return float(v)
def attrs(s): return dict(re.findall(r'(\w+):\s*"([^"]*)"', s))
def to_path(tag, a):
    if tag == 'path': return a['d']
    if tag == 'circle':
        cx, cy, r = num(a['cx']), num(a['cy']), num(a['r'])
        return f"M{cx-r},{cy}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0"
    if tag == 'ellipse':
        cx, cy, rx, ry = num(a['cx']), num(a['cy']), num(a['rx']), num(a['ry'])
        return f"M{cx-rx},{cy}a{rx},{ry} 0 1,0 {2*rx},0a{rx},{ry} 0 1,0 {-2*rx},0"
    if tag == 'line':
        return f"M{a['x1']},{a['y1']}L{a['x2']},{a['y2']}"
    if tag in ('polyline', 'polygon'):
        pts = a['points'].split()
        return 'M' + 'L'.join(pts) + ('Z' if tag == 'polygon' else '')
    if tag == 'rect':
        x, y, w, h = num(a.get('x', 0)), num(a.get('y', 0)), num(a['width']), num(a['height'])
        rx = num(a.get('rx', a.get('ry', 0)))
        if rx == 0: return f"M{x},{y}h{w}v{h}h{-w}Z"
        return (f"M{x+rx},{y}h{w-2*rx}a{rx},{rx} 0 0 1 {rx},{rx}v{h-2*rx}a{rx},{rx} 0 0 1 {-rx},{rx}"
                f"h{-(w-2*rx)}a{rx},{rx} 0 0 1 {-rx},{-rx}v{-(h-2*rx)}a{rx},{rx} 0 0 1 {rx},{-rx}Z")
    raise ValueError(tag)

out = []
for hname in sorted(names):
    src = open(f'{ESM}/{hname}Icon.js').read()
    elems = re.findall(r'\["(\w+)",\s*\{([^}]*)\}\]', src)
    assert elems, hname
    parts = []
    for tag, body in elems:
        a = attrs(body)
        d = to_path(tag, a)
        stroke = a.get('stroke', 'none') != 'none'
        fill = a.get('fill', 'none') != 'none'
        op = a.get('opacity', a.get('fillOpacity', '1'))
        parts.append(f'        p("{d}", stroke = {str(stroke).lower()}, fill = {str(fill).lower()}, width = {num(a.get("strokeWidth", "1.5"))}f, alpha = {num(op)}f)')
    out.append(f'    val {hname}: ImageVector by lazy {{\n        icon("{hname}") {{\n' + '\n'.join('    '+x for x in parts) + '\n        }\n    }')

kt = '''package app.lootchime.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * The icons the app uses, from Hugeicons' free stroke-rounded set (MIT licence, hugeicons.com,
 * package @hugeicons/core-free-icons 4.4.0). Generated from its path data; drawn in black and
 * tinted by [Icon] like any other vector.
 */
object HugeIcons {
    private class Builder(val b: ImageVector.Builder) {
        fun p(d: String, stroke: Boolean, fill: Boolean, width: Float, alpha: Float) {
            b.addPath(
                PathParser().parsePathString(d).toNodes(),
                fill = if (fill) SolidColor(Color.Black) else null,
                fillAlpha = alpha,
                stroke = if (stroke) SolidColor(Color.Black) else null,
                strokeAlpha = alpha,
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }

    private fun icon(name: String, paths: Builder.() -> Unit): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        Builder(b).paths()
        return b.build()
    }

''' + '\n\n'.join(out) + '\n}\n'
open(ROOT+'/ui/components/HugeIcons.kt','w').write(kt)

# Swap usages and drop Material icon imports.
changed = 0
for f in files:
    s = open(f).read()
    if not ICON_REF.search(s): continue
    s = ICON_REF.sub(lambda m: 'HugeIcons.' + MAP[m.group(1)], s)
    s = re.sub(r'^import androidx\.compose\.material\.icons\..*\n', '', s, flags=re.M)
    if '/ui/components/' not in f and 'import app.lootchime.ui.components.HugeIcons\n' not in s:
        i = s.index('\nimport ') + 1
        s = s[:i] + 'import app.lootchime.ui.components.HugeIcons\n' + s[i:]
    open(f,'w').write(s); changed += 1
print('icons', len(out), 'files changed', changed)
