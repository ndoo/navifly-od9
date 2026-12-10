.class public final Lcom/jancar/factorysettings/service/WifiCountryRow;
.super Ljava/lang/Object;
.implements Landroid/view/View$OnClickListener;

.field private static final CODES:Ljava/lang/String; = "AD,AE,AF,AG,AI,AL,AM,AN,AO,AR,AS,AT,AU,AW,AZ,BA,BB,BD,BE,BF,BG,BH,BI,BJ,BM,BN,BO,BR,BS,BT,BW,BY,BZ,CA,CD,CF,CG,CH,CI,CK,CL,CM,CN,CO,CR,CU,CV,CX,CY,CZ,DE,DJ,DK,DM,DO,DZ,EC,EE,EG,ER,ES,ET,EU,FI,FJ,FK,FM,FO,FR,GA,GB,GD,GE,GF,GG,GH,GI,GM,GN,GP,GQ,GR,GT,GU,GW,GY,HK,HN,HR,HT,HU,ID,IE,IL,IM,IN,IQ,IR,IS,IT,JE,JM,JO,JP,KE,KG,KH,KI,KM,KN,KP,KR,KW,KY,KZ,LA,LB,LC,LI,LK,LR,LS,LT,LU,LV,LY,MA,MC,MD,ME,MF,MG,MH,MK,ML,MM,MN,MO,MP,MQ,MR,MS,MT,MU,MV,MW,MX,MY,MZ,NA,NC,NE,NF,NG,NI,NL,NO,NP,NR,NU,NZ,OM,PA,PE,PF,PG,PH,PK,PL,PM,PN,PR,PS,PT,PW,PY,QA,RE,RK,RO,RS,RU,RW,SA,SB,SC,SD,SE,SG,SI,SK,SL,SM,SN,SO,SR,SS,ST,SV,SY,SZ,TC,TD,TF,TG,TH,TJ,TL,TM,TN,TO,TR,TT,TV,TW,TZ,UA,UG,US,UY,UZ,VA,VC,VE,VG,VI,VN,VU,WS,YE,YT,ZA,ZM,ZW"

.field private final ctx:Landroid/content/Context;
.field private picker:Landroid/app/Dialog;
.field private value:Landroid/widget/TextView;

.method private constructor <init>(Landroid/content/Context;)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, Lcom/jancar/factorysettings/service/WifiCountryRow;->ctx:Landroid/content/Context;
    return-void
.end method

.method private static current()Ljava/lang/String;
    .locals 3
    const-string v0, "persist.jancar.wificountrycode"
    const-string v1, ""
    invoke-static {v0, v1}, Landroid/os/SystemProperties;->get(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v2}, Ljava/lang/String;->length()I
    move-result v0
    if-gtz v0, :ret
    const-string v0, "ro.boot.wificountrycode"
    invoke-static {v0, v1}, Landroid/os/SystemProperties;->get(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
    move-result-object v2
    :ret
    return-object v2
.end method

.method private static label(Landroid/content/Context;Landroid/content/res/Resources;Ljava/lang/String;)Landroid/widget/TextView;
    .locals 4
    new-instance v0, Landroid/widget/TextView;
    invoke-direct {v0, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V
    invoke-virtual {v0, p2}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V
    const v1, 0x7f06012a
    invoke-virtual {p1, v1}, Landroid/content/res/Resources;->getDimension(I)F
    move-result v1
    const/4 v2, 0x0
    invoke-virtual {v0, v2, v1}, Landroid/widget/TextView;->setTextSize(IF)V
    const v1, 0x7f05018e
    invoke-virtual {p1, v1}, Landroid/content/res/Resources;->getColor(I)I
    move-result v1
    invoke-virtual {v0, v1}, Landroid/widget/TextView;->setTextColor(I)V
    const/16 v1, 0x10
    invoke-virtual {v0, v1}, Landroid/widget/TextView;->setGravity(I)V
    const v1, 0x7f06014b
    invoke-virtual {p1, v1}, Landroid/content/res/Resources;->getDimensionPixelSize(I)I
    move-result v1
    const v3, 0x7f060144
    invoke-virtual {p1, v3}, Landroid/content/res/Resources;->getDimensionPixelSize(I)I
    move-result v3
    invoke-virtual {v0, v1, v3, v1, v3}, Landroid/widget/TextView;->setPadding(IIII)V
    return-object v0
.end method

.method public static install(Landroid/content/Context;Landroid/app/Dialog;)V
    .locals 10
    const v0, 0x7f0801fb
    invoke-virtual {p1, v0}, Landroid/app/Dialog;->findViewById(I)Landroid/view/View;
    move-result-object v0
    if-eqz v0, :done
    invoke-virtual {v0}, Landroid/view/View;->getParent()Landroid/view/ViewParent;
    move-result-object v1
    check-cast v1, Landroid/view/ViewGroup;
    new-instance v2, Lcom/jancar/factorysettings/service/WifiCountryRow;
    invoke-direct {v2, p0}, Lcom/jancar/factorysettings/service/WifiCountryRow;-><init>(Landroid/content/Context;)V
    invoke-virtual {p0}, Landroid/content/Context;->getResources()Landroid/content/res/Resources;
    move-result-object v3
    new-instance v4, Landroid/widget/LinearLayout;
    invoke-direct {v4, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V
    const v5, 0x7f070485
    invoke-virtual {v3, v5}, Landroid/content/res/Resources;->getDrawable(I)Landroid/graphics/drawable/Drawable;
    move-result-object v5
    invoke-virtual {v4, v5}, Landroid/view/View;->setBackground(Landroid/graphics/drawable/Drawable;)V
    invoke-virtual {v4, v2}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V
    const/16 v5, 0x10
    invoke-virtual {v4, v5}, Landroid/widget/LinearLayout;->setGravity(I)V
    const v5, 0x7f060143
    invoke-virtual {v3, v5}, Landroid/content/res/Resources;->getDimensionPixelSize(I)I
    move-result v5
    invoke-virtual {v4, v5}, Landroid/view/View;->setMinimumHeight(I)V
    const-string v5, "Wi-Fi country code"
    invoke-static {p0, v3, v5}, Lcom/jancar/factorysettings/service/WifiCountryRow;->label(Landroid/content/Context;Landroid/content/res/Resources;Ljava/lang/String;)Landroid/widget/TextView;
    move-result-object v5
    new-instance v6, Landroid/widget/LinearLayout$LayoutParams;
    const/4 v7, 0x0
    const/4 v8, -0x2
    const/high16 v9, 0x3f800000
    invoke-direct {v6, v7, v8, v9}, Landroid/widget/LinearLayout$LayoutParams;-><init>(IIF)V
    invoke-virtual {v5, v6}, Landroid/view/View;->setLayoutParams(Landroid/view/ViewGroup$LayoutParams;)V
    invoke-virtual {v4, v5}, Landroid/view/ViewGroup;->addView(Landroid/view/View;)V
    invoke-static {}, Lcom/jancar/factorysettings/service/WifiCountryRow;->current()Ljava/lang/String;
    move-result-object v5
    invoke-static {p0, v3, v5}, Lcom/jancar/factorysettings/service/WifiCountryRow;->label(Landroid/content/Context;Landroid/content/res/Resources;Ljava/lang/String;)Landroid/widget/TextView;
    move-result-object v5
    iput-object v5, v2, Lcom/jancar/factorysettings/service/WifiCountryRow;->value:Landroid/widget/TextView;
    invoke-virtual {v4, v5}, Landroid/view/ViewGroup;->addView(Landroid/view/View;)V
    invoke-virtual {v0}, Landroid/view/View;->getLayoutParams()Landroid/view/ViewGroup$LayoutParams;
    move-result-object v5
    check-cast v5, Landroid/view/ViewGroup$MarginLayoutParams;
    new-instance v6, Landroid/widget/LinearLayout$LayoutParams;
    invoke-direct {v6, v5}, Landroid/widget/LinearLayout$LayoutParams;-><init>(Landroid/view/ViewGroup$MarginLayoutParams;)V
    invoke-virtual {v1, v0}, Landroid/view/ViewGroup;->indexOfChild(Landroid/view/View;)I
    move-result v7
    add-int/lit8 v7, v7, 0x1
    invoke-virtual {v1, v4, v7, v6}, Landroid/view/ViewGroup;->addView(Landroid/view/View;ILandroid/view/ViewGroup$LayoutParams;)V
    :done
    return-void
.end method

.method private pick(Ljava/lang/String;)V
    .locals 6
    invoke-static {}, Lcom/jancar/factorysettings/service/WifiCountryRow;->current()Ljava/lang/String;
    move-result-object v0
    invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    iget-object v1, p0, Lcom/jancar/factorysettings/service/WifiCountryRow;->picker:Landroid/app/Dialog;
    if-eqz v1, :nodlg
    invoke-virtual {v1}, Landroid/app/Dialog;->dismiss()V
    :nodlg
    if-nez v0, :end
    const-string v0, "persist.jancar.wificountrycode"
    invoke-static {v0, p1}, Landroid/os/SystemProperties;->set(Ljava/lang/String;Ljava/lang/String;)V
    iget-object v0, p0, Lcom/jancar/factorysettings/service/WifiCountryRow;->value:Landroid/widget/TextView;
    invoke-virtual {v0, p1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V
    iget-object v0, p0, Lcom/jancar/factorysettings/service/WifiCountryRow;->ctx:Landroid/content/Context;
    const-string v1, "wifi"
    invoke-virtual {v0, v1}, Landroid/content/Context;->getSystemService(Ljava/lang/String;)Ljava/lang/Object;
    move-result-object v0
    check-cast v0, Landroid/net/wifi/WifiManager;
    const/4 v1, 0x1
    :try_start
    invoke-virtual {v0, p1, v1}, Landroid/net/wifi/WifiManager;->setCountryCode(Ljava/lang/String;Z)V
    :try_end
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :after
    :after
    invoke-virtual {v0}, Landroid/net/wifi/WifiManager;->isWifiEnabled()Z
    move-result v1
    if-eqz v1, :end
    const/4 v1, 0x0
    invoke-virtual {v0, v1}, Landroid/net/wifi/WifiManager;->setWifiEnabled(Z)Z
    new-instance v1, Landroid/os/Handler;
    invoke-static {}, Landroid/os/Looper;->getMainLooper()Landroid/os/Looper;
    move-result-object v2
    invoke-direct {v1, v2}, Landroid/os/Handler;-><init>(Landroid/os/Looper;)V
    new-instance v2, Lcom/jancar/factorysettings/service/WifiCountryRow$Reenable;
    invoke-direct {v2, v0}, Lcom/jancar/factorysettings/service/WifiCountryRow$Reenable;-><init>(Landroid/net/wifi/WifiManager;)V
    const-wide/16 v3, 0xbb8L
    invoke-virtual {v1, v2, v3, v4}, Landroid/os/Handler;->postDelayed(Ljava/lang/Runnable;J)Z
    :end
    return-void
.end method

.method private showPicker()V
    .locals 12
    iget-object v0, p0, Lcom/jancar/factorysettings/service/WifiCountryRow;->ctx:Landroid/content/Context;
    invoke-virtual {v0}, Landroid/content/Context;->getResources()Landroid/content/res/Resources;
    move-result-object v1
    new-instance v2, Landroid/widget/LinearLayout;
    invoke-direct {v2, v0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V
    const/4 v3, 0x1
    invoke-virtual {v2, v3}, Landroid/widget/LinearLayout;->setOrientation(I)V
    invoke-static {}, Lcom/jancar/factorysettings/service/WifiCountryRow;->current()Ljava/lang/String;
    move-result-object v3
    sget-object v4, Lcom/jancar/factorysettings/service/WifiCountryRow;->CODES:Ljava/lang/String;
    const-string v5, ","
    invoke-virtual {v4, v5}, Ljava/lang/String;->split(Ljava/lang/String;)[Ljava/lang/String;
    move-result-object v4
    array-length v5, v4
    const/4 v6, 0x0
    const/4 v11, 0x0
    :loop
    if-ge v6, v5, :built
    aget-object v7, v4, v6
    new-instance v8, Ljava/util/Locale;
    const-string v9, ""
    invoke-direct {v8, v9, v7}, Ljava/util/Locale;-><init>(Ljava/lang/String;Ljava/lang/String;)V
    invoke-virtual {v8}, Ljava/util/Locale;->getDisplayCountry()Ljava/lang/String;
    move-result-object v8
    new-instance v9, Ljava/lang/StringBuilder;
    invoke-direct {v9}, Ljava/lang/StringBuilder;-><init>()V
    invoke-virtual {v9, v7}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v10, "   "
    invoke-virtual {v9, v10}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v9, v8}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v9}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v9
    invoke-static {v0, v1, v9}, Lcom/jancar/factorysettings/service/WifiCountryRow;->label(Landroid/content/Context;Landroid/content/res/Resources;Ljava/lang/String;)Landroid/widget/TextView;
    move-result-object v9
    invoke-virtual {v9, v7}, Landroid/view/View;->setTag(Ljava/lang/Object;)V
    invoke-virtual {v9, p0}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V
    const v10, 0x7f070485
    invoke-virtual {v1, v10}, Landroid/content/res/Resources;->getDrawable(I)Landroid/graphics/drawable/Drawable;
    move-result-object v10
    invoke-virtual {v9, v10}, Landroid/view/View;->setBackground(Landroid/graphics/drawable/Drawable;)V
    invoke-virtual {v7, v3}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v10
    if-eqz v10, :plain
    const v10, 0xff4fc3f7
    invoke-virtual {v9, v10}, Landroid/widget/TextView;->setTextColor(I)V
    move-object v11, v9
    :plain
    invoke-virtual {v2, v9}, Landroid/view/ViewGroup;->addView(Landroid/view/View;)V
    add-int/lit8 v6, v6, 0x1
    goto :loop
    :built
    new-instance v4, Landroid/widget/ScrollView;
    invoke-direct {v4, v0}, Landroid/widget/ScrollView;-><init>(Landroid/content/Context;)V
    invoke-virtual {v4, v2}, Landroid/view/ViewGroup;->addView(Landroid/view/View;)V
    new-instance v5, Landroid/app/Dialog;
    invoke-direct {v5, v0}, Landroid/app/Dialog;-><init>(Landroid/content/Context;)V
    const/4 v6, 0x1
    invoke-virtual {v5, v6}, Landroid/app/Dialog;->requestWindowFeature(I)Z
    invoke-virtual {v5, v4}, Landroid/app/Dialog;->setContentView(Landroid/view/View;)V
    invoke-virtual {v5, v6}, Landroid/app/Dialog;->setCanceledOnTouchOutside(Z)V
    invoke-virtual {v5}, Landroid/app/Dialog;->getWindow()Landroid/view/Window;
    move-result-object v6
    const/16 v7, 0x7d8
    invoke-virtual {v6, v7}, Landroid/view/Window;->setType(I)V
    const v7, 0x7f070484
    invoke-virtual {v6, v7}, Landroid/view/Window;->setBackgroundDrawableResource(I)V
    invoke-virtual {v1}, Landroid/content/res/Resources;->getDisplayMetrics()Landroid/util/DisplayMetrics;
    move-result-object v7
    iget v8, v7, Landroid/util/DisplayMetrics;->widthPixels:I
    iget v7, v7, Landroid/util/DisplayMetrics;->heightPixels:I
    div-int/lit8 v8, v8, 0x2
    mul-int/lit8 v7, v7, 0x9
    div-int/lit8 v7, v7, 0xa
    invoke-virtual {v6, v8, v7}, Landroid/view/Window;->setLayout(II)V
    iput-object v5, p0, Lcom/jancar/factorysettings/service/WifiCountryRow;->picker:Landroid/app/Dialog;
    invoke-virtual {v5}, Landroid/app/Dialog;->show()V
    if-eqz v11, :noscroll
    new-instance v6, Lcom/jancar/factorysettings/service/WifiCountryRow$Scroll;
    invoke-direct {v6, v4, v11}, Lcom/jancar/factorysettings/service/WifiCountryRow$Scroll;-><init>(Landroid/widget/ScrollView;Landroid/view/View;)V
    const-wide/16 v7, 0x96L
    invoke-virtual {v4, v6, v7, v8}, Landroid/view/View;->postDelayed(Ljava/lang/Runnable;J)Z
    :noscroll
    return-void
.end method

.method public onClick(Landroid/view/View;)V
    .locals 2
    invoke-virtual {p1}, Landroid/view/View;->getTag()Ljava/lang/Object;
    move-result-object v0
    instance-of v1, v0, Ljava/lang/String;
    if-eqz v1, :show
    check-cast v0, Ljava/lang/String;
    invoke-direct {p0, v0}, Lcom/jancar/factorysettings/service/WifiCountryRow;->pick(Ljava/lang/String;)V
    return-void
    :show
    invoke-direct {p0}, Lcom/jancar/factorysettings/service/WifiCountryRow;->showPicker()V
    return-void
.end method
