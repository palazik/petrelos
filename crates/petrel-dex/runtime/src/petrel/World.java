// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.util.Locale;
import java.util.Map;

/** Languages, countries and money of the world: their codes of ISO 639, 3166 and 4217, and their names. */
public final class World {
    private World() {}

    /** Country: three letters, money, and its name. */
    private static final String LANDS = ""
        + "AD AND EUR Andorra|AE ARE AED United Arab Emirates|AF AFG AFN Afghanistan|AG ATG XCD Antigua & Barbuda|"
        + "AI AIA XCD Anguilla|AL ALB ALL Albania|AM ARM AMD Armenia|AO AGO AOA Angola|AQ ATA --- Antarctica|"
        + "AR ARG ARS Argentina|AS ASM USD American Samoa|AT AUT EUR Austria|AU AUS AUD Australia|AW ABW AWG Aruba|"
        + "AX ALA EUR Åland Islands|AZ AZE AZN Azerbaijan|BA BIH BAM Bosnia & Herzegovina|BB BRB BBD Barbados|"
        + "BD BGD BDT Bangladesh|BE BEL EUR Belgium|BF BFA XOF Burkina Faso|BG BGR EUR Bulgaria|BH BHR BHD Bahrain|"
        + "BI BDI BIF Burundi|BJ BEN XOF Benin|BL BLM EUR St. Barthélemy|BM BMU BMD Bermuda|BN BRN BND Brunei|"
        + "BO BOL BOB Bolivia|BQ BES USD Caribbean Netherlands|BR BRA BRL Brazil|BS BHS BSD Bahamas|BT BTN BTN Bhutan|"
        + "BV BVT NOK Bouvet Island|BW BWA BWP Botswana|BY BLR BYN Belarus|BZ BLZ BZD Belize|CA CAN CAD Canada|"
        + "CC CCK AUD Cocos (Keeling) Islands|CD COD CDF Congo - Kinshasa|CF CAF XAF Central African Republic|"
        + "CG COG XAF Congo - Brazzaville|CH CHE CHF Switzerland|CI CIV XOF Côte d’Ivoire|CK COK NZD Cook Islands|"
        + "CL CHL CLP Chile|CM CMR XAF Cameroon|CN CHN CNY China|CO COL COP Colombia|CR CRI CRC Costa Rica|"
        + "CU CUB CUP Cuba|CV CPV CVE Cape Verde|CW CUW XCG Curaçao|CX CXR AUD Christmas Island|CY CYP EUR Cyprus|"
        + "CZ CZE CZK Czechia|DE DEU EUR Germany|DJ DJI DJF Djibouti|DK DNK DKK Denmark|DM DMA XCD Dominica|"
        + "DO DOM DOP Dominican Republic|DZ DZA DZD Algeria|EC ECU USD Ecuador|EE EST EUR Estonia|EG EGY EGP Egypt|"
        + "EH ESH MAD Western Sahara|ER ERI ERN Eritrea|ES ESP EUR Spain|ET ETH ETB Ethiopia|FI FIN EUR Finland|"
        + "FJ FJI FJD Fiji|FK FLK FKP Falkland Islands|FM FSM USD Micronesia|FO FRO DKK Faroe Islands|FR FRA EUR France|"
        + "GA GAB XAF Gabon|GB GBR GBP United Kingdom|GD GRD XCD Grenada|GE GEO GEL Georgia|GF GUF EUR French Guiana|"
        + "GG GGY GBP Guernsey|GH GHA GHS Ghana|GI GIB GIP Gibraltar|GL GRL DKK Greenland|GM GMB GMD Gambia|"
        + "GN GIN GNF Guinea|GP GLP EUR Guadeloupe|GQ GNQ XAF Equatorial Guinea|GR GRC EUR Greece|"
        + "GS SGS GBP South Georgia & South Sandwich Islands|GT GTM GTQ Guatemala|GU GUM USD Guam|"
        + "GW GNB XOF Guinea-Bissau|GY GUY GYD Guyana|HK HKG HKD Hong Kong SAR China|HM HMD AUD Heard & McDonald Islands|"
        + "HN HND HNL Honduras|HR HRV EUR Croatia|HT HTI HTG Haiti|HU HUN HUF Hungary|ID IDN IDR Indonesia|"
        + "IE IRL EUR Ireland|IL ISR ILS Israel|IM IMN GBP Isle of Man|IN IND INR India|"
        + "IO IOT USD British Indian Ocean Territory|IQ IRQ IQD Iraq|IR IRN IRR Iran|IS ISL ISK Iceland|IT ITA EUR Italy|"
        + "JE JEY GBP Jersey|JM JAM JMD Jamaica|JO JOR JOD Jordan|JP JPN JPY Japan|KE KEN KES Kenya|KG KGZ KGS Kyrgyzstan|"
        + "KH KHM KHR Cambodia|KI KIR AUD Kiribati|KM COM KMF Comoros|KN KNA XCD St. Kitts & Nevis|KP PRK KPW North Korea|"
        + "KR KOR KRW South Korea|KW KWT KWD Kuwait|KY CYM KYD Cayman Islands|KZ KAZ KZT Kazakhstan|LA LAO LAK Laos|"
        + "LB LBN LBP Lebanon|LC LCA XCD St. Lucia|LI LIE CHF Liechtenstein|LK LKA LKR Sri Lanka|LR LBR LRD Liberia|"
        + "LS LSO LSL Lesotho|LT LTU EUR Lithuania|LU LUX EUR Luxembourg|LV LVA EUR Latvia|LY LBY LYD Libya|"
        + "MA MAR MAD Morocco|MC MCO EUR Monaco|MD MDA MDL Moldova|ME MNE EUR Montenegro|MF MAF EUR St. Martin|"
        + "MG MDG MGA Madagascar|MH MHL USD Marshall Islands|MK MKD MKD North Macedonia|ML MLI XOF Mali|"
        + "MM MMR MMK Myanmar (Burma)|MN MNG MNT Mongolia|MO MAC MOP Macao SAR China|MP MNP USD Northern Mariana Islands|"
        + "MQ MTQ EUR Martinique|MR MRT MRU Mauritania|MS MSR XCD Montserrat|MT MLT EUR Malta|MU MUS MUR Mauritius|"
        + "MV MDV MVR Maldives|MW MWI MWK Malawi|MX MEX MXN Mexico|MY MYS MYR Malaysia|MZ MOZ MZN Mozambique|"
        + "NA NAM NAD Namibia|NC NCL XPF New Caledonia|NE NER XOF Niger|NF NFK AUD Norfolk Island|NG NGA NGN Nigeria|"
        + "NI NIC NIO Nicaragua|NL NLD EUR Netherlands|NO NOR NOK Norway|NP NPL NPR Nepal|NR NRU AUD Nauru|"
        + "NU NIU NZD Niue|NZ NZL NZD New Zealand|OM OMN OMR Oman|PA PAN PAB Panama|PE PER PEN Peru|"
        + "PF PYF XPF French Polynesia|PG PNG PGK Papua New Guinea|PH PHL PHP Philippines|PK PAK PKR Pakistan|"
        + "PL POL PLN Poland|PM SPM EUR St. Pierre & Miquelon|PN PCN NZD Pitcairn Islands|PR PRI USD Puerto Rico|"
        + "PS PSE ILS Palestinian Territories|PT PRT EUR Portugal|PW PLW USD Palau|PY PRY PYG Paraguay|QA QAT QAR Qatar|"
        + "RE REU EUR Réunion|RO ROU RON Romania|RS SRB RSD Serbia|RU RUS RUB Russia|RW RWA RWF Rwanda|"
        + "SA SAU SAR Saudi Arabia|SB SLB SBD Solomon Islands|SC SYC SCR Seychelles|SD SDN SDG Sudan|SE SWE SEK Sweden|"
        + "SG SGP SGD Singapore|SH SHN SHP St. Helena|SI SVN EUR Slovenia|SJ SJM NOK Svalbard & Jan Mayen|"
        + "SK SVK EUR Slovakia|SL SLE SLE Sierra Leone|SM SMR EUR San Marino|SN SEN XOF Senegal|SO SOM SOS Somalia|"
        + "SR SUR SRD Suriname|SS SSD SSP South Sudan|ST STP STN São Tomé & Príncipe|SV SLV SVC El Salvador|"
        + "SX SXM XCG Sint Maarten|SY SYR SYP Syria|SZ SWZ SZL Eswatini|TC TCA USD Turks & Caicos Islands|TD TCD XAF Chad|"
        + "TF ATF EUR French Southern Territories|TG TGO XOF Togo|TH THA THB Thailand|TJ TJK TJS Tajikistan|"
        + "TK TKL NZD Tokelau|TL TLS USD Timor-Leste|TM TKM TMT Turkmenistan|TN TUN TND Tunisia|TO TON TOP Tonga|"
        + "TR TUR TRY Türkiye|TT TTO TTD Trinidad & Tobago|TV TUV AUD Tuvalu|TW TWN TWD Taiwan|TZ TZA TZS Tanzania|"
        + "UA UKR UAH Ukraine|UG UGA UGX Uganda|UM UMI USD U.S. Outlying Islands|US USA USD United States|"
        + "UY URY UYU Uruguay|UZ UZB UZS Uzbekistan|VA VAT EUR Vatican City|VC VCT XCD St. Vincent & Grenadines|"
        + "VE VEN VES Venezuela|VG VGB USD British Virgin Islands|VI VIR USD U.S. Virgin Islands|VN VNM VND Vietnam|"
        + "VU VUT VUV Vanuatu|WF WLF XPF Wallis & Futuna|WS WSM WST Samoa|YE YEM YER Yemen|YT MYT EUR Mayotte|"
        + "ZA ZAF ZAR South Africa|ZM ZMB ZMW Zambia|ZW ZWE ZWG Zimbabwe|";

    /** Languages of two letters: three letters, and the name. */
    private static final String LANGUAGES = ""
        + "aa aar Afar|ab abk Abkhazian|ae ave Avestan|af afr Afrikaans|ak aka Akan|am amh Amharic|an arg Aragonese|"
        + "ar ara Arabic|as asm Assamese|av ava Avaric|ay aym Aymara|az aze Azerbaijani|ba bak Bashkir|be bel Belarusian|"
        + "bg bul Bulgarian|bh bih Bihari|bi bis Bislama|bm bam Bambara|bn ben Bangla|bo bod Tibetan|br bre Breton|"
        + "bs bos Bosnian|ca cat Catalan|ce che Chechen|ch cha Chamorro|co cos Corsican|cr cre Cree|cs ces Czech|"
        + "cu chu Church Slavic|cv chv Chuvash|cy cym Welsh|da dan Danish|de deu German|dv div Divehi|dz dzo Dzongkha|"
        + "ee ewe Ewe|el ell Greek|en eng English|eo epo Esperanto|es spa Spanish|et est Estonian|eu eus Basque|"
        + "fa fas Persian|ff ful Fula|fi fin Finnish|fj fij Fijian|fo fao Faroese|fr fra French|fy fry Western Frisian|"
        + "ga gle Irish|gd gla Scottish Gaelic|gl glg Galician|gn grn Guarani|gu guj Gujarati|gv glv Manx|ha hau Hausa|"
        + "he heb Hebrew|hi hin Hindi|ho hmo Hiri Motu|hr hrv Croatian|ht hat Haitian Creole|hu hun Hungarian|"
        + "hy hye Armenian|hz her Herero|ia ina Interlingua|id ind Indonesian|ie ile Interlingue|ig ibo Igbo|"
        + "ii iii Sichuan Yi|ik ipk Inupiaq|in ind Indonesian|io ido Ido|is isl Icelandic|it ita Italian|iu iku Inuktitut|"
        + "iw heb Hebrew|ja jpn Japanese|ji yid Yiddish|jv jav Javanese|ka kat Georgian|kg kon Kongo|ki kik Kikuyu|"
        + "kj kua Kuanyama|kk kaz Kazakh|kl kal Kalaallisut|km khm Khmer|kn kan Kannada|ko kor Korean|kr kau Kanuri|"
        + "ks kas Kashmiri|ku kur Kurdish|kv kom Komi|kw cor Cornish|ky kir Kyrgyz|la lat Latin|lb ltz Luxembourgish|"
        + "lg lug Ganda|li lim Limburgish|ln lin Lingala|lo lao Lao|lt lit Lithuanian|lu lub Luba-Katanga|lv lav Latvian|"
        + "mg mlg Malagasy|mh mah Marshallese|mi mri Māori|mk mkd Macedonian|ml mal Malayalam|mn mon Mongolian|"
        + "mo mol Moldavian|mr mar Marathi|ms msa Malay|mt mlt Maltese|my mya Burmese|na nau Nauru|"
        + "nb nob Norwegian Bokmål|nd nde North Ndebele|ne nep Nepali|ng ndo Ndonga|nl nld Dutch|nn nno Norwegian Nynorsk|"
        + "no nor Norwegian|nr nbl South Ndebele|nv nav Navajo|ny nya Nyanja|oc oci Occitan|oj oji Ojibwa|om orm Oromo|"
        + "or ori Odia|os oss Ossetic|pa pan Punjabi|pi pli Pali|pl pol Polish|ps pus Pashto|pt por Portuguese|"
        + "qu que Quechua|rm roh Romansh|rn run Rundi|ro ron Romanian|ru rus Russian|rw kin Kinyarwanda|sa san Sanskrit|"
        + "sc srd Sardinian|sd snd Sindhi|se sme Northern Sami|sg sag Sango|si sin Sinhala|sk slk Slovak|sl slv Slovenian|"
        + "sm smo Samoan|sn sna Shona|so som Somali|sq sqi Albanian|sr srp Serbian|ss ssw Swati|st sot Southern Sotho|"
        + "su sun Sundanese|sv swe Swedish|sw swa Swahili|ta tam Tamil|te tel Telugu|tg tgk Tajik|th tha Thai|"
        + "ti tir Tigrinya|tk tuk Turkmen|tl tgl Tagalog|tn tsn Tswana|to ton Tongan|tr tur Turkish|ts tso Tsonga|"
        + "tt tat Tatar|tw twi Twi|ty tah Tahitian|ug uig Uyghur|uk ukr Ukrainian|ur urd Urdu|uz uzb Uzbek|ve ven Venda|"
        + "vi vie Vietnamese|vo vol Volapük|wa wln Walloon|wo wol Wolof|xh xho Xhosa|yi yid Yiddish|yo yor Yoruba|"
        + "za zha Zhuang|zh zho Chinese|zu zul Zulu|";

    /** Languages that only have three letters. */
    private static final String MORE = ""
        + "ast Asturian|ceb Cebuano|chr Cherokee|ckb Central Kurdish|dsb Lower Sorbian|fil Filipino|fur Friulian|"
        + "gsw Swiss German|haw Hawaiian|hsb Upper Sorbian|jbo Lojban|kab Kabyle|kok Konkani|mai Maithili|nan Min Nan Chinese|"
        + "nds Low German|sah Yakut|sat Santali|smn Inari Sami|tlh Klingon|tok Toki Pona|tzm Central Atlas Tamazight|"
        + "wuu Wu Chinese|yue Cantonese|";

    /** What languages call themselves. */
    private static final String OWN = ""
        + "af Afrikaans|am አማርኛ|ar العربية|as অসমীয়া|ast asturianu|az azərbaycan|be беларуская|bg български|bn বাংলা|"
        + "br brezhoneg|bs bosanski|ca català|cs čeština|cy Cymraeg|da dansk|de Deutsch|el Ελληνικά|en English|"
        + "eo esperanto|es español|et eesti|eu euskara|fa فارسی|fi suomi|fil Filipino|fo føroyskt|fr français|ga Gaeilge|"
        + "gd Gàidhlig|gl galego|gsw Schwiizertüütsch|gu ગુજરાતી|haw ʻŌlelo Hawaiʻi|he עברית|hi हिन्दी|hr hrvatski|"
        + "hu magyar|hy հայերեն|id Indonesia|is íslenska|it italiano|ja 日本語|ka ქართული|kk қазақ тілі|km ខ្មែរ|kn ಕನ್ನಡ|"
        + "ko 한국어|ky кыргызча|lb Lëtzebuergesch|lo ລາວ|lt lietuvių|lv latviešu|mk македонски|ml മലയാളം|mn монгол|mr मराठी|"
        + "ms Melayu|mt Malti|my မြန်မာ|nb norsk bokmål|ne नेपाली|nl Nederlands|nn norsk nynorsk|no norsk|or ଓଡ଼ିଆ|"
        + "pa ਪੰਜਾਬੀ|pl polski|ps پښتو|pt português|rm rumantsch|ro română|ru русский|si සිංහල|sk slovenčina|"
        + "sl slovenščina|sq shqip|sr српски|sv svenska|sw Kiswahili|ta தமிழ்|te తెలుగు|th ไทย|tr Türkçe|uk українська|"
        + "ur اردو|uz o‘zbek|vi Tiếng Việt|yi ייִדיש|yue 粵語|zh 中文|zu isiZulu|";

    /** What countries are called in a language of theirs. */
    private static final String OWN_LANDS = ""
        + "ar_AE الإمارات العربية المتحدة|ar_EG مصر|ar_SA المملكة العربية السعودية|be_BY Беларусь|bg_BG България|"
        + "bn_BD বাংলাদেশ|ca_ES Espanya|cs_CZ Česko|da_DK Danmark|de_AT Österreich|de_BE Belgien|de_CH Schweiz|"
        + "de_DE Deutschland|de_LI Liechtenstein|de_LU Luxemburg|el_CY Κύπρος|el_GR Ελλάδα|es_ES España|es_MX México|"
        + "es_PE Perú|es_US Estados Unidos|es_419 Latinoamérica|et_EE Eesti|eu_ES Espainia|fa_IR ایران|fi_FI Suomi|"
        + "fil_PH Pilipinas|fr_BE Belgique|fr_CH Suisse|fr_FR France|fr_LU Luxembourg|ga_IE Éire|gl_ES España|he_IL ישראל|"
        + "hi_IN भारत|hr_HR Hrvatska|hu_HU Magyarország|hy_AM Հայաստան|id_ID Indonesia|is_IS Ísland|it_CH Svizzera|"
        + "it_IT Italia|ja_JP 日本|ka_GE საქართველო|kk_KZ Қазақстан|ko_KR 대한민국|ko_KP 조선민주주의인민공화국|lt_LT Lietuva|"
        + "lv_LV Latvija|mk_MK Северна Македонија|nb_NO Norge|nl_BE België|nl_NL Nederland|nn_NO Noreg|no_NO Norge|"
        + "pl_PL Polska|pt_BR Brasil|ro_RO România|ru_RU Россия|ru_UA Украина|ru_BY Беларусь|ru_KZ Казахстан|"
        + "sk_SK Slovensko|sl_SI Slovenija|sq_AL Shqipëri|sr_RS Србија|sv_FI Finland|sv_SE Sverige|ta_IN இந்தியா|"
        + "te_IN భారతదేశం|th_TH ไทย|tr_CY Kıbrıs|tr_TR Türkiye|uk_UA Україна|vi_VN Việt Nam|zh_CN 中国|zh_HK 中國香港特別行政區|"
        + "zh_SG 新加坡|zh_TW 台灣|";

    /** Kinds of letters. */
    private static final String SCRIPTS = ""
        + "Arab Arabic|Armn Armenian|Beng Bangla|Cans Unified Canadian Aboriginal Syllabics|Cher Cherokee|Cyrl Cyrillic|"
        + "Deva Devanagari|Ethi Ethiopic|Geor Georgian|Grek Greek|Gujr Gujarati|Guru Gurmukhi|Hang Hangul|Hani Han|"
        + "Hans Simplified|Hant Traditional|Hebr Hebrew|Hira Hiragana|Jpan Japanese|Kana Katakana|Khmr Khmer|Knda Kannada|"
        + "Kore Korean|Laoo Lao|Latn Latin|Mlym Malayalam|Mong Mongolian|Mymr Myanmar|Orya Odia|Sinh Sinhala|Taml Tamil|"
        + "Telu Telugu|Tfng Tifinagh|Thaa Thaana|Thai Thai|Tibt Tibetan|";

    /** Money: number, how many digits come after the point, and its name. */
    private static final String MONEY = ""
        + "AED 784 2 United Arab Emirates Dirham|AFN 971 2 Afghan Afghani|ALL 008 2 Albanian Lek|AMD 051 2 Armenian Dram|"
        + "ANG 532 2 Netherlands Antillean Guilder|AOA 973 2 Angolan Kwanza|ARS 032 2 Argentine Peso|"
        + "AUD 036 2 Australian Dollar|AWG 533 2 Aruban Florin|AZN 944 2 Azerbaijani Manat|"
        + "BAM 977 2 Bosnia-Herzegovina Convertible Mark|BBD 052 2 Barbadian Dollar|BDT 050 2 Bangladeshi Taka|"
        + "BGN 975 2 Bulgarian Lev|BHD 048 3 Bahraini Dinar|BIF 108 0 Burundian Franc|BMD 060 2 Bermudan Dollar|"
        + "BND 096 2 Brunei Dollar|BOB 068 2 Bolivian Boliviano|BOV 984 2 Bolivian Mvdol|BRL 986 2 Brazilian Real|"
        + "BSD 044 2 Bahamian Dollar|BTN 064 2 Bhutanese Ngultrum|BWP 072 2 Botswanan Pula|BYN 933 2 Belarusian Ruble|"
        + "BZD 084 2 Belize Dollar|CAD 124 2 Canadian Dollar|CDF 976 2 Congolese Franc|CHE 947 2 WIR Euro|"
        + "CHF 756 2 Swiss Franc|CHW 948 2 WIR Franc|CLF 990 4 Chilean Unit of Account (UF)|CLP 152 0 Chilean Peso|"
        + "CNY 156 2 Chinese Yuan|COP 170 2 Colombian Peso|COU 970 2 Colombian Real Value Unit|"
        + "CRC 188 2 Costa Rican Colón|CUC 931 2 Cuban Convertible Peso|CUP 192 2 Cuban Peso|"
        + "CVE 132 2 Cape Verdean Escudo|CZK 203 2 Czech Koruna|DJF 262 0 Djiboutian Franc|DKK 208 2 Danish Krone|"
        + "DOP 214 2 Dominican Peso|DZD 012 2 Algerian Dinar|EGP 818 2 Egyptian Pound|ERN 232 2 Eritrean Nakfa|"
        + "ETB 230 2 Ethiopian Birr|EUR 978 2 Euro|FJD 242 2 Fijian Dollar|FKP 238 2 Falkland Islands Pound|"
        + "GBP 826 2 British Pound|GEL 981 2 Georgian Lari|GHS 936 2 Ghanaian Cedi|GIP 292 2 Gibraltar Pound|"
        + "GMD 270 2 Gambian Dalasi|GNF 324 0 Guinean Franc|GTQ 320 2 Guatemalan Quetzal|GYD 328 2 Guyanaese Dollar|"
        + "HKD 344 2 Hong Kong Dollar|HNL 340 2 Honduran Lempira|HRK 191 2 Croatian Kuna|HTG 332 2 Haitian Gourde|"
        + "HUF 348 2 Hungarian Forint|IDR 360 2 Indonesian Rupiah|ILS 376 2 Israeli New Shekel|INR 356 2 Indian Rupee|"
        + "IQD 368 3 Iraqi Dinar|IRR 364 2 Iranian Rial|ISK 352 0 Icelandic Króna|JMD 388 2 Jamaican Dollar|"
        + "JOD 400 3 Jordanian Dinar|JPY 392 0 Japanese Yen|KES 404 2 Kenyan Shilling|KGS 417 2 Kyrgystani Som|"
        + "KHR 116 2 Cambodian Riel|KMF 174 0 Comorian Franc|KPW 408 2 North Korean Won|KRW 410 0 South Korean Won|"
        + "KWD 414 3 Kuwaiti Dinar|KYD 136 2 Cayman Islands Dollar|KZT 398 2 Kazakhstani Tenge|LAK 418 2 Laotian Kip|"
        + "LBP 422 2 Lebanese Pound|LKR 144 2 Sri Lankan Rupee|LRD 430 2 Liberian Dollar|LSL 426 2 Lesotho Loti|"
        + "LYD 434 3 Libyan Dinar|MAD 504 2 Moroccan Dirham|MDL 498 2 Moldovan Leu|MGA 969 2 Malagasy Ariary|"
        + "MKD 807 2 Macedonian Denar|MMK 104 2 Myanmar Kyat|MNT 496 2 Mongolian Tugrik|MOP 446 2 Macanese Pataca|"
        + "MRU 929 2 Mauritanian Ouguiya|MUR 480 2 Mauritian Rupee|MVR 462 2 Maldivian Rufiyaa|MWK 454 2 Malawian Kwacha|"
        + "MXN 484 2 Mexican Peso|MXV 979 2 Mexican Investment Unit|MYR 458 2 Malaysian Ringgit|"
        + "MZN 943 2 Mozambican Metical|NAD 516 2 Namibian Dollar|NGN 566 2 Nigerian Naira|NIO 558 2 Nicaraguan Córdoba|"
        + "NOK 578 2 Norwegian Krone|NPR 524 2 Nepalese Rupee|NZD 554 2 New Zealand Dollar|OMR 512 3 Omani Rial|"
        + "PAB 590 2 Panamanian Balboa|PEN 604 2 Peruvian Sol|PGK 598 2 Papua New Guinean Kina|PHP 608 2 Philippine Peso|"
        + "PKR 586 2 Pakistani Rupee|PLN 985 2 Polish Zloty|PYG 600 0 Paraguayan Guarani|QAR 634 2 Qatari Riyal|"
        + "RON 946 2 Romanian Leu|RSD 941 2 Serbian Dinar|RUB 643 2 Russian Ruble|RWF 646 0 Rwandan Franc|"
        + "SAR 682 2 Saudi Riyal|SBD 090 2 Solomon Islands Dollar|SCR 690 2 Seychellois Rupee|SDG 938 2 Sudanese Pound|"
        + "SEK 752 2 Swedish Krona|SGD 702 2 Singapore Dollar|SHP 654 2 St. Helena Pound|SLE 925 2 Sierra Leonean Leone|"
        + "SLL 694 2 Sierra Leonean Leone (1964—2022)|SOS 706 2 Somali Shilling|SRD 968 2 Surinamese Dollar|"
        + "SSP 728 2 South Sudanese Pound|STN 930 2 São Tomé & Príncipe Dobra|SVC 222 2 Salvadoran Colón|"
        + "SYP 760 2 Syrian Pound|SZL 748 2 Swazi Lilangeni|THB 764 2 Thai Baht|TJS 972 2 Tajikistani Somoni|"
        + "TMT 934 2 Turkmenistani Manat|TND 788 3 Tunisian Dinar|TOP 776 2 Tongan Paʻanga|TRY 949 2 Turkish Lira|"
        + "TTD 780 2 Trinidad & Tobago Dollar|TWD 901 2 New Taiwan Dollar|TZS 834 2 Tanzanian Shilling|"
        + "UAH 980 2 Ukrainian Hryvnia|UGX 800 0 Ugandan Shilling|USD 840 2 US Dollar|USN 997 2 US Dollar (Next day)|"
        + "UYI 940 0 Uruguayan Peso (Indexed Units)|UYU 858 2 Uruguayan Peso|UZS 860 2 Uzbekistani Som|"
        + "VED 926 2 Bolívar Soberano|VES 928 2 Venezuelan Bolívar|VND 704 0 Vietnamese Dong|VUV 548 0 Vanuatu Vatu|"
        + "WST 882 2 Samoan Tala|XAF 950 0 Central African CFA Franc|XAG 961 -1 Silver|XAU 959 -1 Gold|"
        + "XBA 955 -1 European Composite Unit|XBB 956 -1 European Monetary Unit|XBC 957 -1 European Unit of Account (XBC)|"
        + "XBD 958 -1 European Unit of Account (XBD)|XCD 951 2 East Caribbean Dollar|XDR 960 -1 Special Drawing Rights|"
        + "XOF 952 0 West African CFA Franc|XPD 964 -1 Palladium|XPF 953 0 CFP Franc|XPT 962 -1 Platinum|XSU 994 -1 Sucre|"
        + "XTS 963 -1 Testing Currency Code|XUA 965 -1 ADB Unit of Account|XXX 999 -1 Unknown Currency|"
        + "YER 886 2 Yemeni Rial|ZAR 710 2 South African Rand|ZMW 967 2 Zambian Kwacha|ZWL 932 2 Zimbabwean Dollar (2009)|"
        + "XCG 532 2 Caribbean guilder|ZWG 924 2 Zimbabwean Gold|XAD 396 2 Arab Accounting Dinar|"
        + "ADP 020 0 Andorran Peseta|AFA 004 2 Afghan Afghani (1927–2002)|ATS 040 2 Austrian Schilling|AYM 945 2 AYM|"
        + "AZM 031 2 Azerbaijani Manat (1993–2006)|BEF 056 0 Belgian Franc|BGL 100 2 Bulgarian Hard Lev|"
        + "BYB 112 0 Belarusian Ruble (1994–1999)|BYR 974 0 Belarusian Ruble (2000–2016)|"
        + "CSD 891 2 Serbian Dinar (2002–2006)|CYP 196 2 Cypriot Pound|DEM 276 2 German Mark|EEK 233 2 Estonian Kroon|"
        + "ESP 724 0 Spanish Peseta|FIM 246 2 Finnish Markka|FRF 250 2 French Franc|GHC 288 2 Ghanaian Cedi (1979–2007)|"
        + "GRD 300 0 Greek Drachma|GWP 624 2 Guinea-Bissau Peso|IEP 372 2 Irish Pound|ITL 380 0 Italian Lira|"
        + "LTL 440 2 Lithuanian Litas|LUF 442 0 Luxembourgian Franc|LVL 428 2 Latvian Lats|MGF 450 0 Malagasy Franc|"
        + "MRO 478 2 Mauritanian Ouguiya (1973–2017)|MTL 470 2 Maltese Lira|MZM 508 2 Mozambican Metical (1980–2006)|"
        + "NLG 528 2 Dutch Guilder|PTE 620 0 Portuguese Escudo|ROL 642 2 Romanian Leu (1952–2006)|"
        + "RUR 810 2 Russian Ruble (1991–1998)|SDD 736 2 Sudanese Dinar (1992–2007)|SIT 705 2 Slovenian Tolar|"
        + "SKK 703 2 Slovak Koruna|SRG 740 2 Surinamese Guilder|STD 678 2 São Tomé & Príncipe Dobra (1977–2017)|"
        + "TMM 795 2 Turkmenistani Manat (1993–2009)|TPE 626 0 Timorese Escudo|TRL 792 0 Turkish Lira (1922–2005)|"
        + "USS 998 2 US Dollar (Same day)|VEB 862 2 Venezuelan Bolívar (1871–2008)|"
        + "VEF 937 2 Venezuelan Bolívar (2008–2018)|XFO 000 -1 French Gold Franc|XFU 000 -1 French UIC-Franc|"
        + "YUM 891 2 Yugoslavian New Dinar (1994–2002)|ZMK 894 2 Zambian Kwacha (1968–2012)|"
        + "ZWD 716 2 Zimbabwean Dollar (1980–2008)|ZWN 942 2 ZWN|ZWR 935 2 Zimbabwean Dollar (2008)|";

    /** Ways to write or speak. */
    private static final String VARIANTS = ""
        + "1901 Traditional German orthography|1994 Standardized Resian orthography|1996 German orthography of 1996|"
        + "FONIPA IPA Phonetics|NY Nynorsk|PINYIN Pinyin Romanization|POSIX Computer|SCOTLAND Scottish Standard English|"
        + "TARASK Taraskievica orthography|VALENCIA Valencian|WADEGILE Wade-Giles Romanization|";

    /** The sign of money where it is used. */
    private static final String SIGNS = ""
        + "AED د.إ.‏|AMD ֏|ARS $|AUD $|AZN ₼|BDT ৳|CAD $|CLP $|CNY ¥|COP $|CZK Kč|DKK kr.|EGP ج.م.‏|GEL ₾|GHS GH₵|HUF Ft|"
        + "IDR Rp|ILS ₪|JPY ￥|KES Ksh|KZT ₸|MXN $|MYR RM|NGN ₦|NOK kr|NZD $|PEN S/|PHP ₱|PKR Rs|PLN zł|RUB ₽|SAR ر.س.‏|"
        + "SEK kr|SGD $|THB ฿|TRY ₺|TWD $|UAH ₴|UYU $|ZAR R|";

    /** The sign of money elsewhere. */
    private static final String SIGNS_ABROAD = ""
        + "AUD A$|BRL R$|CAD CA$|CNY CN¥|EUR €|GBP £|HKD HK$|ILS ₪|INR ₹|JPY ¥|KRW ₩|MXN MX$|NZD NZ$|PHP ₱|TWD NT$|USD $|"
        + "VND ₫|XAF FCFA|XCD EC$|XOF F CFA|XPF CFPF|XXX ¤|";

    public static final Map<String, String> lands = table(LANDS), languages = table(LANGUAGES), money = table(MONEY);
    private static final Map<String, String> more = table(MORE), own = table(OWN), ownLands = table(OWN_LANDS), scripts = table(SCRIPTS), variants = table(VARIANTS), signs = table(SIGNS), abroad = table(SIGNS_ABROAD);

    private static Map<String, String> table(String text) {
        Map<String, String> out = new java.util.TreeMap<>();
        for (int at = 0, end; at < text.length(); at = end + 1) {
            end = text.indexOf('|', at);
            int gap = text.indexOf(' ', at);
            out.put(text.substring(at, gap), text.substring(gap + 1, end));
        }
        return out;
    }

    /** The part of a line at this place, where the last part may have blanks in it. */
    public static String part(Map<String, String> all, String key, int part) {
        String line = all.get(key);
        return line == null ? null : line.split(" ", all == languages ? 2 : 3)[part];
    }

    /** A name in the own language if that is asked for and known, and else in English. */
    public static String language(String code, Locale in) {
        String name = in.getLanguage().equals(code) ? own.get(code) : null;
        if (name == null) name = part(languages, code, 1);
        return name != null ? name : more.getOrDefault(code, code);
    }

    public static String land(String code, Locale in) {
        String name = ownLands.get(in.getLanguage() + "_" + code);
        if (name == null) name = code.equals("419") ? "Latin America" : code.equals("001") ? "world" : code.equals("150") ? "Europe" : part(lands, code, 2);
        return name != null ? name : code;
    }

    public static String script(String code, Locale in) {
        String own = (in.getLanguage() + code).equals("zhHans") ? "简体" : (in.getLanguage() + code).equals("zhHant") ? "繁體" : null;
        return own != null ? own : scripts.getOrDefault(code, code);
    }

    public static String variant(String code) { return variants.getOrDefault(code.toUpperCase(Locale.ROOT), code); }

    /** The sign that people write for money in a country. */
    public static String sign(String code, Locale in) {
        boolean here = code.equals(part(lands, in.getCountry(), 1));
        if (code.equals("USD") && in.getLanguage().equals("en") && " CA AU NZ SG HK ".contains(" " + in.getCountry() + " ")) return "US$";
        String sign = here ? signs.get(code) : null;
        return sign != null ? sign : abroad.getOrDefault(code, code);
    }

    /** All that has a name of its own here. */
    public static Locale[] known() {
        java.util.LinkedHashSet<Locale> all = new java.util.LinkedHashSet<>();
        all.add(Locale.ROOT);
        for (String language : own.keySet()) all.add(Locale.of(language));
        for (String land : new String[] {"AU", "CA", "GB", "IE", "IN", "NZ", "US", "ZA"}) all.add(Locale.of("en", land));
        for (String both : ownLands.keySet()) all.add(Locale.of(both.substring(0, both.indexOf('_')), both.substring(both.indexOf('_') + 1)));
        return all.toArray(new Locale[0]);
    }
}
