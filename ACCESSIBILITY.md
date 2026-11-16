[English](#experimental-app-installation--accessibility-permission-guide) | [日本語](#実験用アプリのインストールとユーザー補助権限の有効化ガイド) | [中文](#实验软件安装与无障碍权限开启指南)

---

# Experimental App Installation & Accessibility Permission Guide

Since this experimental app is not distributed through an official app store, Android's built-in security protections will be triggered during installation and permission setup. Please follow the steps below to install and configure the app.

## Step 1: Disable Google Play Protect (If Installation Is Blocked)

If you see a "Blocked by Play Protect" message without an **"Install anyway"** button when installing the APK, temporarily turn off app scanning first:

1. Open the **Google Play Store** app on your phone.
2. Tap your **profile icon** in the top-right corner, then select **Play Protect**.
3. Tap the **Settings icon (gear icon)** in the top-right corner.
4. Turn off **Scan apps with Play Protect**, and complete identity verification (fingerprint or screen lock PIN/password) when prompted.
5. Return to your file manager and tap the APK file again to complete the installation.

> **Security Note:** Once the app is installed, we recommend returning here to turn Play Protect back on to keep your device secure.

## Step 2: Allow Restricted Settings & Enable Accessibility Permission

On Android 13 and later, apps installed outside an official app store cannot be granted Accessibility permission directly by default (the toggle will appear grayed out or show a "Restricted setting" message). Please follow these steps in order:

### 1. Trigger the Permission Request
1. Open **Settings** > **Accessibility**.
2. Under "Downloaded apps", find and tap **`[App Name]`**.
3. A "Restricted setting / For your security, this setting is currently unavailable" dialog will appear. Tap **OK** to dismiss it (this step is required to unlock the option in the next step).

### 2. Allow Restricted Settings
1. Open **Settings** > **Apps** > **See all apps**, then find and tap **`[App Name]`** to open its App info page.
2. Tap the **three-dot menu icon (`⋮`)** in the top-right corner.
3. Select **Allow restricted settings**, and confirm using your fingerprint or screen lock PIN/password.
   *(Note: If the three-dot icon does not appear in the top-right corner, please verify that you completed Step 1 above, or check whether your device is running Android 12 or earlier.)*

### 3. Enable the Accessibility Permission
1. Go back to **Settings** > **Accessibility** > **`[App Name]`**.
2. The toggle should now be active. Turn on **Use `[App Name]`** and tap **Allow** on the confirmation prompt.

## Troubleshooting

* **Cannot find the "Accessibility" menu:** Menu paths vary slightly across phone brands. You can search directly for `Accessibility` in the search bar at the top of **Settings**.
* **Permission turns off automatically:** Some custom Android skins (such as MIUI, ColorOS, One UI, etc.) may revoke Accessibility permissions during background cleanup. We recommend going to **App info > Battery**, setting it to **Unrestricted**, and locking the app in the recent apps (multitasking) screen.

---

# 実験用アプリのインストールとユーザー補助権限の有効化ガイド

本実験用アプリは公式アプリストア（Google Play）で公開されていないため、インストールおよび権限付与の際に Android システムのセキュリティ保護機能が作動します。以下の手順に従ってインストールと設定を行ってください。

## ステップ 1：Google Play プロテクトの一時解除（インストールがブロックされた場合）

APK ファイルのインストール時に「Play プロテクトによりブロックされました」と表示され、**「インストールする」ボタンが表示されない場合**は、以下の手順でスキャン機能を一時的にオフにしてください：

1. スマートフォンで **Google Play ストア** を開きます。
2. 右上の **プロフィールアイコン** をタップし、**Play プロテクト** を選択します。
3. 右上の **設定アイコン（歯車マーク）** をタップします。
4. **Play プロテクトによるアプリのスキャン** をオフにし、画面の指示に従って本人確認（指紋認証または画面ロックの PIN・パスワード）を行います。
5. ファイルマネージャーに戻り、再度 APK ファイルをタップしてインストールを完了させます。

> **セキュリティに関するご注意：** アプリのインストール完了後は、日常的なセキュリティ確保のため、この画面に戻って Play プロテクトを再度オンにすることを推奨します。

## ステップ 2：「制限付き設定」の解除とユーザー補助権限の有効化

Android 13 以降の端末では、公式アプリストア以外からインストールされたアプリに対して、初期状態ではユーザー補助権限を直接有効化できません（スイッチがグレーアウトし、「制限付き設定」と表示されます）。必ず以下の順番で操作してください：

### 1. 権限リクエストのトリガー（必須）
1. スマートフォンの **設定** > **ユーザー補助** を開きます。
2. 「ダウンロードしたアプリ」の一覧から **`[App Name]`** を探してタップします。
3. 「制限付き設定 / セキュリティ保護のため、この設定は現在使用できません」というポップアップが表示されたら、**OK** をタップして閉じます（※次の手順でロック解除オプションを表示させるために必要な操作です）。

### 2. 制限付き設定を許可する
1. スマートフォンの **設定** > **アプリ** > **すべてのアプリを表示**（または **〇〇個のアプリをすべて表示**）を開き、**`[App Name]`** をタップして「アプリ情報」画面を開きます。
2. 画面右上の **三点メニューアイコン（`⋮`）** をタップします。
3. **制限付き設定を許可** を選択し、指紋認証または画面ロックの PIN・パスワードで認証を行います。
   *(注：右上に三点アイコンが表示されない場合は、上記「1. 権限リクエストのトリガー」が完了しているか確認するか、端末の OS が Android 12 以下でないかご確認ください。)*

### 3. ユーザー補助権限を正式に有効化する
1. 再度、**設定** > **ユーザー補助** > **`[App Name]`** に移動します。
2. スイッチが操作可能になっているので、**`[App Name]` の使用** をオンにし、確認ポップアップで **許可** をタップします。

## トラブルシューティング

* **「ユーザー補助」メニューが見つからない場合：** メーカーや機種によってメニューの階層が多少異なる場合があります。**設定** 画面上部の検索バーで `ユーザー補助` または `Accessibility` と検索してください。
* **権限が自動的にオフになる場合：** 一部のカスタム OS（MIUI、ColorOS、One UI など）では、バックグラウンドのメモリ解放時にユーザー補助権限が自動的に無効化されることがあります。**アプリ情報 > バッテリー**（または **アプリのバッテリー使用量**）から **制限なし** に設定し、マルチタスク（履歴）画面で該当アプリをロックすることを推奨します。

---

# 实验软件安装与无障碍权限开启指南

由于本实验软件未上架官方应用商店，安装及授权时会触发 Android 系统的安全保护机制。请按照以下步骤完成安装与配置。

## 第一步：解除 Google Play 保护机制（如遇到安装被拦截）

如果在安装 APK 时提示“已由 Play 保护机制拦截”且**没有“仍然安装”按钮**，请先临时关闭扫描功能：

1. 打开手机上的 **Google Play 商店（Play Store）**。
2. 点击右上角的 **个人头像**，选择 **Play 保护机制（Play Protect）**。
3. 点击右上角的 **设置图标（齿轮形状）**。
4. 关闭 **使用 Play 保护机制扫描应用（Scan apps with Play Protect）**，按提示完成身份验证（指纹或锁屏密码）。
5. 返回文件管理器，重新点击 APK 安装包完成安装。

> **安全提示：** 软件安装成功后，建议回到此处重新开启 Play 保护机制，以保障日常使用安全。

## 第二步：解除“受限设置”并开启无障碍权限

在 Android 13 及以上系统中，非应用商店安装的软件默认无法直接开启无障碍权限（开关会显示为灰色或提示“受限设置”）。请按以下顺序操作：

### 1. 触发权限请求
1. 打开手机 **设置（Settings）** > **无障碍（Accessibility）**。
2. 在“已下载的应用”列表中找到并点击 **`[App Name]`**。
3. 此时系统会弹出“受限设置 / 出于安全考虑，此设置目前不可用”的提示，点击 **确定** 关闭弹窗即可（此步骤用于激活下一步的解锁选项）。

### 2. 允许受限设置
1. 打开手机 **设置（Settings）** > **应用（Apps）** > **查看全部应用（See all apps）**，找到并点击 **`[App Name]`** 进入应用信息页。
2. 点击页面右上角的 **三点菜单图标（`⋮`）**。
3. 选择 **允许受限设置（Allow restricted settings）**，并使用指纹或锁屏密码确认。
   *(注：如果右上角没有三点图标，请确认是否已完成第 1 步，或检查当前系统是否为 Android 12 及以下版本。)*

### 3. 正式开启无障碍权限
1. 再次前往 **设置（Settings）** > **无障碍（Accessibility）** > **`[App Name]`**。
2. 此时开关已恢复正常，开启 **使用 `[App Name]`（Use `[App Name]`）** 并在确认弹窗中点击 **允许（Allow）**。

## 常见问题排查

* **找不到“无障碍”菜单：** 不同品牌手机的菜单路径略有差异，可直接在手机 **设置** 顶部的搜索框中搜索 `无障碍` 或 `Accessibility`。
* **权限自动关闭：** 部分国产定制系统（如 MIUI、ColorOS、OneUI 等）会在后台清理时回收无障碍权限，建议在 **应用信息 > 电池（Battery）** 中将其设为 **无限制（Unrestricted）**，并在多任务界面锁定该应用。
