.class final Lcom/android/settings/wifi/CountryPicker$Pick;
.super Ljava/lang/Object;
.implements Landroid/content/DialogInterface$OnClickListener;

.field private final codes:[Ljava/lang/String;
.field private final ctx:Landroid/content/Context;

.method constructor <init>(Landroid/content/Context;[Ljava/lang/String;)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, Lcom/android/settings/wifi/CountryPicker$Pick;->ctx:Landroid/content/Context;
    iput-object p2, p0, Lcom/android/settings/wifi/CountryPicker$Pick;->codes:[Ljava/lang/String;
    return-void
.end method

.method public onClick(Landroid/content/DialogInterface;I)V
    .locals 2
    invoke-interface {p1}, Landroid/content/DialogInterface;->dismiss()V
    iget-object v0, p0, Lcom/android/settings/wifi/CountryPicker$Pick;->ctx:Landroid/content/Context;
    iget-object v1, p0, Lcom/android/settings/wifi/CountryPicker$Pick;->codes:[Ljava/lang/String;
    aget-object v1, v1, p2
    invoke-static {v0, v1}, Lcom/android/settings/wifi/CountryPicker;->pick(Landroid/content/Context;Ljava/lang/String;)V
    return-void
.end method
