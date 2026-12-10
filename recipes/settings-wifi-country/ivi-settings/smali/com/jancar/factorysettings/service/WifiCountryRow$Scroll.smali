.class final Lcom/jancar/factorysettings/service/WifiCountryRow$Scroll;
.super Ljava/lang/Object;
.implements Ljava/lang/Runnable;

.field private final sv:Landroid/widget/ScrollView;
.field private final target:Landroid/view/View;

.method constructor <init>(Landroid/widget/ScrollView;Landroid/view/View;)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, Lcom/jancar/factorysettings/service/WifiCountryRow$Scroll;->sv:Landroid/widget/ScrollView;
    iput-object p2, p0, Lcom/jancar/factorysettings/service/WifiCountryRow$Scroll;->target:Landroid/view/View;
    return-void
.end method

.method public run()V
    .locals 3
    iget-object v0, p0, Lcom/jancar/factorysettings/service/WifiCountryRow$Scroll;->sv:Landroid/widget/ScrollView;
    iget-object v1, p0, Lcom/jancar/factorysettings/service/WifiCountryRow$Scroll;->target:Landroid/view/View;
    invoke-virtual {v1}, Landroid/view/View;->getTop()I
    move-result v1
    const/4 v2, 0x0
    invoke-virtual {v0, v2, v1}, Landroid/view/View;->scrollTo(II)V
    return-void
.end method
