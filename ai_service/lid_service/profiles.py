"""语种元数据与词表（纯数据，无第三方依赖）。

覆盖 15 个语种，与 FunASR 多语模型支持范围一致：zh en yue ja ko vi id th ms tl ar hi pt nl pl。
"""

from __future__ import annotations

# 对外语种代码（ISO-639-1 风格；粤语用 yue） -> 展示名
LANGUAGE_NAMES: dict[str, str] = {
    "zh": "中文",
    "en": "English",
    "yue": "粤语",
    "ja": "日本語",
    "ko": "한국어",
    "vi": "Tiếng Việt",
    "id": "Bahasa Indonesia",
    "th": "ไทย",
    "ms": "Bahasa Melayu",
    "tl": "Filipino",
    "ar": "العربية",
    "hi": "हिन्दी",
    "pt": "Português",
    "nl": "Nederlands",
    "pl": "Polski",
}

# 声学 LID（w2v_base_lid15_v2）训练标签（ISO-639-3） -> 对外语种代码
# 与模型 checkpoint 的 labels 列表一致；15 语种闭集。
LID_CODE_BY_LABEL: dict[str, str] = {
    "cmn": "zh",
    "eng": "en",
    "yue": "yue",
    "jpn": "ja",
    "kor": "ko",
    "vie": "vi",
    "ind": "id",
    "tha": "th",
    "msa": "ms",
    "tgl": "tl",
    "ara": "ar",
    "hin": "hi",
    "por": "pt",
    "nld": "nl",
    "pol": "pl",
}

# 文字区段 -> 语种（Unicode 码点闭区间）
SCRIPT_RANGES: tuple[tuple[int, int, str], ...] = (
    (0x3040, 0x30FF, "ja"),  # 平假名 + 片假名
    (0xAC00, 0xD7AF, "ko"),  # 谚文音节
    (0x1100, 0x11FF, "ko"),  # 谚文字母
    (0x0E00, 0x0E7F, "th"),  # 泰文
    (0x0600, 0x06FF, "ar"),  # 阿拉伯文
    (0x0900, 0x097F, "hi"),  # 天城文
)

# 汉字区段
HAN_RANGES: tuple[tuple[int, int], ...] = ((0x4E00, 0x9FFF), (0x3400, 0x4DBF), (0xF900, 0xFAFF))

# 粤语书写特征字（出现任意一个即判为粤语）
CANTONESE_MARKERS: tuple[str, ...] = ("唔", "嘅", "咁", "喺", "冇", "佢", "睇", "咗", "嗰", "咩", "嘢", "唔該", "呢個")

# 拉丁语种高分词（功能词 + 平台高频词），全部小写
LEXICON: dict[str, frozenset[str]] = {
    "en": frozenset("""
        the and is are am was were be been being to of in on at for with from by about into
        how what when where who whom whose why can could would should do does did done
        i you we they he she it this that these those my your our their his her its
        please thanks thank hello hi yes no not have has had will would need want help
        order reset password task publish message account login sign find get make pay
        money time day today tomorrow sorry could may might must shall let me us
        post create delete edit change update view send receive reply share report
        profile settings setting notification language support service user username
    """.split()),
    "vi": frozenset("""
        và của không được tôi là cho những các một có trong người này với để khi làm thế nào
        xin chào cảm ơn bao nhiêu tiền giúp đặt hàng mật khẩu tài khoản tin nhắn đăng công việc
        muốn cần phải đã đang sẽ rồi nhé ạ vui lòng sửa đổi tìm kiếm thông báo cài đặt
        bạn anh chị em chúng ta họ nó gì sao tại đâu ai
    """.split()),
    "id": frozenset("""
        yang dan untuk tidak saya dengan bisa apa ini itu ada dari dalam akan sudah belum
        bagaimana cara tolong terima kasih pesan akun kata sandi bantuan tugas
        buat publish kirim pesan pengaturan profil masuk keluar cari ubah hapus
        anda kamu kami kita mereka dia siapa kapan dimana mengapa berapa mau ingin perlu
        mengatur ulang sandi akun kirim belum bisa
    """.split()),
    "ms": frozenset("""
        yang dan untuk tidak saya dengan boleh apa ini itu ada dari dalam akan sudah belum
        bagaimana cara tolong terima kasih pesan akaun kata laluan bantuan tugasan
        nak hendak buat hantar tetapan profil log masuk keluar cari ubah padam
        anda kamu kami kita mereka dia siapa bila mana kenapa berapa mahu ingin perlu
        menetapkan semula tetapkan
    """.split()),
    "tl": frozenset("""
        ang ng mga hindi ako para sa po ba at ay na si ni kay ko mo ito iyan
        paano sino ano kailan saan bakit salamat pakiusap tulong gusto kailangan
        gumawa mag mensahe password account gumawa magpadala i-set up profile
        ikaw siya kami tayo sila may wala oo hindi po
    """.split()),
    "pt": frozenset("""
        que não para com uma um você como meu minha é os as do da dos das em no na por se
        mais muito obrigado obrigada olá favor preciso ajuda senha conta mensagem publicar
        tarefa quero posso onde quando porque qual quem isto isso aqui também já
        fazer criar enviar receber alterar excluir perfil configurações notificação
    """.split()),
    "nl": frozenset("""
        het een niet van ik dat hoe mijn je jij is zijn de en voor met kan kun wat waarom
        graag bedankt hallo help wachtwoord account bericht taak plaatsen
        wil graag nodig heb hebben waar wanneer wie welke deze dit ook al
        maken sturen ontvangen wijzigen verwijderen profiel instellingen melding
    """.split()),
    "pl": frozenset("""
        nie jest się jak dla mój moja czy proszę dziękuję cześć dzień dobry mam chcę
        potrzebuję pomoc hasło konto wiadomość opublikować zadanie gdzie kiedy co
        to ten ta te są być mam mieć chciałbym mogę może ktoś jaki która
        zrobić wysłać odebrać zmienić usunąć profil ustawienia powiadomienie
    """.split()),
}

# 各拉丁语种的独有变音字符（出现即加分）
DIACRITIC_HINTS: dict[str, frozenset[str]] = {
    "vi": frozenset("ăâđêôơưạảấầẩẫậắằẳẵặẹẻẽếềểễệỉịọỏốồổỗộớờởỡợụủứừửữựỳỵỷỹ"),
    "pl": frozenset("ąćęłńóśźż"),
    "pt": frozenset("ãõç"),
    "nl": frozenset("ëïĳ"),
    "tl": frozenset("ñ"),
}

# 拉丁语种判定支持范围（与 LEXICON 一致）
LATIN_LANGUAGES: tuple[str, ...] = ("en", "vi", "id", "ms", "tl", "pt", "nl", "pl")