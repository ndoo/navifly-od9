.class final Lcom/jancar/factorysettings/service/WifiCountryRow$Reenable;
.super Ljava/lang/Object;
.implements Ljava/lang/Runnable;

.field private final wm:Landroid/net/wifi/WifiManager;

.method constructor <init>(Landroid/net/wifi/WifiManager;)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, Lcom/jancar/factorysettings/service/WifiCountryRow$Reenable;->wm:Landroid/net/wifi/WifiManager;
    return-void
.end method

.method public run()V
    .locals 2
    iget-object v0, p0, Lcom/jancar/factorysettings/service/WifiCountryRow$Reenable;->wm:Landroid/net/wifi/WifiManager;
    const/4 v1, 0x1
    invoke-virtual {v0, v1}, Landroid/net/wifi/WifiManager;->setWifiEnabled(Z)Z
    return-void
.end method
