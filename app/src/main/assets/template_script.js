// Новый виджет Scriptable
const w = new ListWidget()
w.backgroundColor = new Color("1c1c1e")

const title = w.addText("Привет, Android 👋")
title.font = Font.boldSystemFont(16)
title.textColor = Color.white()

w.addSpacer()

const sub = w.addText(new Date().toLocaleTimeString())
sub.font = Font.systemFont(11)
sub.textColor = Color.gray()

Script.setWidget(w)
if (config.runsInApp) w.presentMedium()
Script.complete()
