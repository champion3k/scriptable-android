/*
 * Scriptable runtime shim for Android.
 * Implements the subset of the Scriptable API used by widgets.
 * The native side serializes the widget tree to JSON and draws it.
 */
(function (global) {
    "use strict";

    var Bridge = global.Bridge || {};
    var ctx = {
        scriptName: "",
        parameter: "",
        family: "medium",
        runsInApp: false,
        familyLocked: true,
        filesDir: "/"
    };

    var rootWidget = null;
    var logs = [];
    var finished = false;

    function pushLog(level, args) {
        try {
            var parts = [];
            for (var i = 0; i < args.length; i++) {
                parts.push(stringifyValue(args[i]));
            }
            var line = parts.join(" ");
            logs.push((level && level !== "log" ? level + ": " : "") + line);
            if (logs.length > 300) logs.shift();
            if (Bridge.log) Bridge.log(level + ": " + line);
        } catch (e) {
            /* ignore logging failures */
        }
    }

    function stringifyValue(value) {
        if (typeof value === "string") return value;
        if (value instanceof Error) return value.stack || value.message;
        try {
            var json = JSON.stringify(value);
            return json === undefined ? String(value) : json;
        } catch (e) {
            return String(value);
        }
    }

    var console = {
        log: function () { pushLog("log", arguments); },
        info: function () { pushLog("info", arguments); },
        warn: function () { pushLog("warn", arguments); },
        error: function () { pushLog("error", arguments); },
        debug: function () { pushLog("debug", arguments); }
    };

    /* ------------------------------------------------------------------ */
    /* Colors                                                              */
    /* ------------------------------------------------------------------ */

    function pad2(value) {
        var s = Math.round(value).toString(16);
        return s.length < 2 ? "0" + s : s;
    }

    function normalizeColor(input) {
        if (input === null || input === undefined) return null;
        if (typeof input === "object" && input._hex) return input._hex;
        var s = String(input).trim();
        if (!s) return null;

        var rgb = s.match(/^rgba?\(([^)]+)\)$/i);
        if (rgb) {
            var parts = rgb[1].split(",");
            var r = parseFloat(parts[0]);
            var g = parseFloat(parts[1]);
            var b = parseFloat(parts[2]);
            var a = parts.length > 3 ? parseFloat(parts[3]) : 1;
            return "#" + pad2(Math.max(0, Math.min(255, a * 255))) +
                pad2(Math.max(0, Math.min(255, r))) +
                pad2(Math.max(0, Math.min(255, g))) +
                pad2(Math.max(0, Math.min(255, b)));
        }

        if (s.charAt(0) === "#") s = s.substring(1);
        if (/^[0-9a-fA-F]{3}$/.test(s)) {
            s = s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
        }
        if (/^[0-9a-fA-F]{6}$/.test(s)) return "#FF" + s.toUpperCase();
        if (/^[0-9a-fA-F]{8}$/.test(s)) return "#" + s.toUpperCase();
        return null;
    }

    function withAlpha(hex, alpha) {
        if (!hex) return hex;
        var a = Math.max(0, Math.min(1, Number(alpha)));
        return "#" + pad2(a * 255) + hex.substring(3);
    }

    function Color(value, alpha) {
        var hex = normalizeColor(value) || "#FF000000";
        this._hex = alpha === undefined || alpha === null ? hex : withAlpha(hex, alpha);
    }
    Color.prototype.toString = function () { return this._hex; };
    Color.dynamic = function (light, dark) { return dark || light; };
    Color.clear = function () { return new Color("#00000000"); };
    Color.black = function () { return new Color("#FF000000"); };
    Color.white = function () { return new Color("#FFFFFFFF"); };
    Color.gray = function () { return new Color("#FF8E8E93"); };
    Color.lightGray = function () { return new Color("#FFD1D1D6"); };
    Color.darkGray = function () { return new Color("#FF3A3A3C"); };
    Color.red = function () { return new Color("#FFFF453A"); };
    Color.orange = function () { return new Color("#FFFF9F0A"); };
    Color.yellow = function () { return new Color("#FFFFD60A"); };
    Color.green = function () { return new Color("#FF30D158"); };
    Color.blue = function () { return new Color("#FF0A84FF"); };
    Color.purple = function () { return new Color("#FFBF5AF2"); };
    Color.brown = function () { return new Color("#FFAC8E68"); };
    Color.cyan = function () { return new Color("#FF64D2FF"); };
    Color.magenta = function () { return new Color("#FFFF375F"); };

    /* ------------------------------------------------------------------ */
    /* Fonts, sizes                                                        */
    /* ------------------------------------------------------------------ */

    function Font(size, bold, italic, mono, name) {
        this.size = size === undefined || size === null ? 12 : Number(size);
        this.bold = !!bold;
        this.italic = !!italic;
        this.mono = !!mono;
        this.name = name || null;
    }
    Font.systemFont = function (size) { return new Font(size, false, false, false); };
    Font.boldSystemFont = function (size) { return new Font(size, true, false, false); };
    Font.semiboldSystemFont = function (size) { return new Font(size, true, false, false); };
    Font.mediumSystemFont = function (size) { return new Font(size, false, false, false); };
    Font.lightSystemFont = function (size) { return new Font(size, false, false, false); };
    Font.thinSystemFont = function (size) { return new Font(size, false, false, false); };
    Font.italicSystemFont = function (size) { return new Font(size, false, true, false); };
    Font.monospacedSystemFont = function (size) { return new Font(size, false, false, true); };
    Font.monospacedDigitSystemFont = function (size) { return new Font(size, false, false, true); };
    Font.customFont = function (name, size) { return new Font(size, false, false, false, name); };

    function Size(width, height) {
        this.width = width === undefined ? 0 : Number(width);
        this.height = height === undefined ? 0 : Number(height);
    }

    function Point(x, y) {
        this.x = x === undefined ? 0 : Number(x);
        this.y = y === undefined ? 0 : Number(y);
    }

    function Rect(x, y, width, height) {
        this.x = x || 0;
        this.y = y || 0;
        this.width = width || 0;
        this.height = height || 0;
    }

    /* ------------------------------------------------------------------ */
    /* Widgets                                                             */
    /* ------------------------------------------------------------------ */

    function Widget(type) {
        this.type = type;
        this.children = [];
        this.layout = "h";
        this.backgroundColor = null;
        this.backgroundImage = null;
        this.cornerRadius = 0;
        this.spacing = 0;
        this.padding = [0, 0, 0, 0];
        this.size = new Size(0, 0);
        this.opacity = 1;
        this.url = null;
        this.refreshAfterDate = null;
        this._align = "left";
        this._length = null;

        if (type === "text") {
            this.text = "";
            this.font = null;
            this.textColor = null;
            this.lineLimit = 0;
            this.minimumScaleFactor = 1;
            this.shadowColor = null;
            this.shadowRadius = 0;
            this.shadowOffset = null;
        }
        if (type === "image") {
            this.image = null;
            this.imageSize = null;
            this.resizable = true;
            this.tintColor = null;
            this.contentMode = "fit";
        }
    }

    Widget.prototype.addText = function (text) {
        var node = new Widget("text");
        node.text = text === null || text === undefined ? "" : String(text);
        this.children.push(node);
        return node;
    };
    Widget.prototype.addStack = function () {
        var node = new Widget("stack");
        this.children.push(node);
        return node;
    };
    Widget.prototype.addImage = function (image) {
        var node = new Widget("image");
        node.image = image;
        this.children.push(node);
        return node;
    };
    Widget.prototype.addSpacer = function (length) {
        var node = new Widget("spacer");
        if (length !== undefined && length !== null) node._length = Number(length);
        this.children.push(node);
        return node;
    };
    Widget.prototype.addDate = function (date) {
        var node = new Widget("text");
        node.text = date instanceof Date ? date.toLocaleString() : String(date);
        this.children.push(node);
        return node;
    };
    Widget.prototype.layoutHorizontally = function () {
        this.layout = "h";
        return this;
    };
    Widget.prototype.layoutVertically = function () {
        this.layout = "v";
        return this;
    };
    Widget.prototype.setPadding = function (top, leading, bottom, trailing) {
        this.padding = [
            Number(top) || 0,
            Number(leading) || 0,
            Number(bottom) || 0,
            Number(trailing) || 0
        ];
        return this;
    };
    Widget.prototype.useDefaultPadding = function () {
        this.padding = this.type === "root" ? [16, 16, 16, 16] : [0, 0, 0, 0];
        return this;
    };
    Widget.prototype.centerAlignText = function () { this._align = "center"; return this; };
    Widget.prototype.leftAlignText = function () { this._align = "left"; return this; };
    Widget.prototype.rightAlignText = function () { this._align = "right"; return this; };
    Widget.prototype.presentSmall = function () { return this; };
    Widget.prototype.presentMedium = function () { return this; };
    Widget.prototype.presentLarge = function () { return this; };
    Widget.prototype.presentAccessoryRectangular = function () { return this; };
    Widget.prototype.presentAccessoryInline = function () { return this; };
    Widget.prototype.presentAccessoryCircular = function () { return this; };

    function ListWidget() {
        Widget.call(this, "root");
        this.layout = "v";
        this.padding = [16, 16, 16, 16];
        this.backgroundColor = new Color("#1C1C1E");
    }
    ListWidget.prototype = Object.create(Widget.prototype);
    ListWidget.prototype.constructor = ListWidget;

    function WidgetStack() { Widget.call(this, "stack"); }
    WidgetStack.prototype = Object.create(Widget.prototype);
    WidgetStack.prototype.constructor = WidgetStack;

    function WidgetText() { Widget.call(this, "text"); }
    WidgetText.prototype = Object.create(Widget.prototype);
    WidgetText.prototype.constructor = WidgetText;

    function WidgetImage() { Widget.call(this, "image"); }
    WidgetImage.prototype = Object.create(Widget.prototype);
    WidgetImage.prototype.constructor = WidgetImage;

    function WidgetSpacer() { Widget.call(this, "spacer"); }
    WidgetSpacer.prototype = Object.create(Widget.prototype);
    WidgetSpacer.prototype.constructor = WidgetSpacer;

    /* ------------------------------------------------------------------ */
    /* Images                                                              */
    /* ------------------------------------------------------------------ */

    function Image(dataUrl) {
        this._data = dataUrl || null;
    }
    Image.prototype.size = function () {
        return new Size(0, 0);
    };

    /* ------------------------------------------------------------------ */
    /* HTTP                                                                */
    /* ------------------------------------------------------------------ */

    function httpRequest(request, binary) {
        if (!Bridge.http) throw new Error("Сетевой мост недоступен");
        var payload = JSON.stringify({
            url: String(request.url),
            method: String(request.method || "GET").toUpperCase(),
            headers: request.headers || {},
            body: request.body === null || request.body === undefined ? null : String(request.body),
            timeout: Math.max(5, Math.min(120, Number(request.timeoutInterval) || 30))
        });
        var raw = binary ? Bridge.httpBase64(payload) : Bridge.http(payload);
        var response;
        try {
            response = JSON.parse(raw);
        } catch (e) {
            throw new Error("Некорректный ответ сетевого моста");
        }
        if (!response.ok) {
            throw new Error(response.error || "HTTP " + (response.status || ""));
        }
        return response;
    }

    function Request(url) {
        this.url = String(url);
        this.method = "GET";
        this.headers = {};
        this.body = null;
        this.timeoutInterval = 30;
        this.response = null;
    }
    Request.prototype.loadString = function () {
        var response = httpRequest(this, false);
        this.response = response;
        return Promise.resolve(response.body === undefined ? "" : response.body);
    };
    Request.prototype.loadJSON = function () {
        return this.loadString().then(function (text) { return JSON.parse(text); });
    };
    Request.prototype.loadImage = function () {
        var response = httpRequest(this, true);
        this.response = response;
        var contentType = response.contentType || "image/png";
        return Promise.resolve(new Image("data:" + contentType + ";base64," + (response.base64 || "")));
    };

    /* ------------------------------------------------------------------ */
    /* File manager                                                        */
    /* ------------------------------------------------------------------ */

    function FileManager() {}
    FileManager.local = function () { return new FileManager(); };
    FileManager.iCloud = function () { return new FileManager(); };
    FileManager.prototype.documentsDirectory = function () { return ctx.filesDir; };
    FileManager.prototype.libraryDirectory = function () { return ctx.filesDir; };
    FileManager.prototype.temporaryDirectory = function () { return ctx.filesDir; };
    FileManager.prototype.joinPath = function (base) {
        var path = String(base || "");
        for (var i = 1; i < arguments.length; i++) {
            var part = String(arguments[i]);
            if (!part) continue;
            if (path.endsWith("/")) path += part.replace(/^\/+/, "");
            else path += "/" + part.replace(/^\/+/, "");
        }
        return path;
    };
    FileManager.prototype.fileName = function (path, includeExtension) {
        var name = String(path).split("/").pop();
        if (!includeExtension) {
            var dot = name.lastIndexOf(".");
            if (dot > 0) name = name.substring(0, dot);
        }
        return name;
    };
    FileManager.prototype.fileExists = function (path) { return !!Bridge.fileExists(String(path)); };
    FileManager.prototype.readString = function (path) { return Bridge.readString(String(path)); };
    FileManager.prototype.writeString = function (path, content) {
        Bridge.writeString(String(path), String(content));
    };
    FileManager.prototype.readJSON = function (path) { return JSON.parse(this.readString(path)); };
    FileManager.prototype.writeJSON = function (path, value) {
        this.writeString(path, JSON.stringify(value));
    };
    FileManager.prototype.readImage = function (path) {
        return new Image("data:image/png;base64," + Bridge.readBase64(String(path)));
    };
    FileManager.prototype.remove = function (path) { Bridge.delete(String(path)); };
    FileManager.prototype.createDirectory = function (path, intermediate) {
        Bridge.mkdir(String(path));
    };
    FileManager.prototype.listContents = function (path) {
        return JSON.parse(Bridge.list(String(path)));
    };
    FileManager.prototype.isFile = function (path) { return !!Bridge.isFile(String(path)); };
    FileManager.prototype.isDirectory = function (path) { return !!Bridge.isDirectory(String(path)); };
    FileManager.prototype.copy = function (from, to) {
        Bridge.writeString(String(to), Bridge.readString(String(from)));
    };
    FileManager.prototype.move = function (from, to) {
        this.copy(from, to);
        this.remove(from);
    };

    /* ------------------------------------------------------------------ */
    /* Misc API stubs                                                      */
    /* ------------------------------------------------------------------ */

    function Alert() {
        this.title = "";
        this.message = "";
        this.actions = [];
    }
    Alert.prototype.addAction = function (title) { this.actions.push(title); return this; };
    Alert.prototype.addDestructiveAction = function (title) { this.actions.push(title); return this; };
    Alert.prototype.addCancelAction = function (title) { this.actions.push(title); return this; };
    Alert.prototype.present = function () {
        if (Bridge.notify) Bridge.notify((this.title ? this.title + "\n" : "") + this.message);
        return Promise.resolve(this.actions.length ? this.actions[0] : null);
    };
    Alert.prototype.presentAlert = Alert.prototype.present;
    Alert.prototype.presentSheet = Alert.prototype.present;

    function Notification() { this.title = ""; this.body = ""; }
    Notification.prototype.schedule = function () { return Promise.resolve(); };
    Notification.prototype.remove = function () {};
    Notification.prototype.removeAll = function () {};

    var Device = {
        name: function () { return "Android"; },
        model: function () { return deviceInfo().model; },
        systemName: function () { return "Android"; },
        systemVersion: function () { return deviceInfo().sdk; },
        isDarkMode: function () { return !!deviceInfo().dark; },
        screenSize: function () { return new Size(deviceInfo().width, deviceInfo().height); },
        screenResolution: function () { return new Size(deviceInfo().width, deviceInfo().height); },
        locale: function () { return deviceInfo().locale; },
        language: function () { return deviceInfo().locale; }
    };

    function _deviceCache() {
        if (!_deviceCache.value) {
            try {
                _deviceCache.value = JSON.parse(Bridge.device ? Bridge.device() : "{}");
            } catch (e) {
                _deviceCache.value = {};
            }
        }
        return _deviceCache.value;
    }
    function deviceInfo() {
        var info = _deviceCache();
        return {
            model: info.model || "Android",
            sdk: info.sdk || "",
            dark: info.dark === undefined ? true : info.dark,
            width: info.width || 390,
            height: info.height || 844,
            locale: info.locale || "ru"
        };
    }

    var UUID = {
        string: function () {
            var chars = "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx";
            return chars.replace(/[xy]/g, function (c) {
                var r = Math.random() * 16 | 0;
                var v = c === "x" ? r : (r & 0x3 | 0x8);
                return v.toString(16);
            });
        }
    };

    var Pasteboard = {
        copy: function (text) { if (Bridge.copyText) Bridge.copyText(String(text)); },
        paste: function () { return Bridge.pasteText ? Bridge.pasteText() : ""; },
        copyString: function (text) { Pasteboard.copy(text); },
        pasteString: function () { return Pasteboard.paste(); }
    };

    function Keychain() {}
    Keychain.contains = function () { return false; };
    Keychain.get = function () { return null; };
    Keychain.set = function () {};
    Keychain.remove = function () {};

    var URLScheme = {
        allParameters: function () { return {}; },
        parameter: function () { return null; },
        open: function (url) { if (Bridge.openUrl) Bridge.openUrl(String(url)); }
    };

    var Script = {
        name: function () { return ctx.scriptName; },
        setWidget: function (widget) { rootWidget = widget; },
        complete: function () {},
        setShortcut: function () {}
    };

    /* ------------------------------------------------------------------ */
    /* Serialization                                                       */
    /* ------------------------------------------------------------------ */

    function serializeFont(font) {
        if (!font) return null;
        return {
            size: Number(font.size) || 12,
            bold: !!font.bold,
            italic: !!font.italic,
            mono: !!font.mono,
            name: font.name || null
        };
    }

    function serializeNode(node) {
        var out = {
            type: node.type === "root" ? "stack" : node.type,
            layout: node.layout || "v",
            bg: normalizeColor(node.backgroundColor),
            radius: Number(node.cornerRadius) || 0,
            spacing: Number(node.spacing) || 0,
            padding: node.padding || [0, 0, 0, 0],
            size: [node.size ? Number(node.size.width) || 0 : 0, node.size ? Number(node.size.height) || 0 : 0],
            opacity: node.opacity === undefined || node.opacity === null ? 1 : Number(node.opacity),
            align: node._align || "left",
            url: node.url || null
        };

        if (node.type === "text") {
            out.text = node.text === null || node.text === undefined ? "" : String(node.text);
            out.font = serializeFont(node.font);
            out.color = normalizeColor(node.textColor);
            out.lineLimit = Number(node.lineLimit) || 0;
            out.minScale = Number(node.minimumScaleFactor) || 1;
            if (node.shadowColor) {
                out.shadow = {
                    color: normalizeColor(node.shadowColor),
                    radius: Number(node.shadowRadius) || 0,
                    x: node.shadowOffset ? Number(node.shadowOffset.x) || 0 : 0,
                    y: node.shadowOffset ? Number(node.shadowOffset.y) || 0 : 0
                };
            }
        }

        if (node.type === "image") {
            out.image = node.image && node.image._data ? node.image._data : null;
            out.contentMode = node.contentMode || "fit";
            out.tint = normalizeColor(node.tintColor);
        }

        if (node.type === "spacer") {
            out.length = node._length === null || node._length === undefined ? null : Number(node._length);
        }

        out.children = [];
        for (var i = 0; i < node.children.length; i++) {
            out.children.push(serializeNode(node.children[i]));
        }
        return out;
    }

    function finish(error) {
        if (finished) return;
        finished = true;
        var result;
        if (error) {
            result = {
                ok: false,
                error: String(error && error.stack ? error.stack : error),
                logs: logs.slice(-100)
            };
        } else if (!rootWidget) {
            result = {
                ok: false,
                error: "Скрипт не установил виджет. Вызовите Script.setWidget(widget).",
                logs: logs.slice(-100)
            };
        } else {
            var refresh = null;
            if (rootWidget.refreshAfterDate) {
                var value = rootWidget.refreshAfterDate;
                refresh = value instanceof Date ? value.getTime() : Number(value);
                if (!isFinite(refresh)) refresh = null;
            }
            result = {
                ok: true,
                widget: serializeNode(rootWidget),
                refreshAfterDate: refresh,
                logs: logs.slice(-100)
            };
        }
        try {
            Bridge.finish(String(ctx.token || ""), JSON.stringify(result));
        } catch (e) {
            if (global.console) global.console.error(e);
        }
    }

    /* ------------------------------------------------------------------ */
    /* Entry point                                                         */
    /* ------------------------------------------------------------------ */

    var config = { widgetFamily: "medium", runsInApp: false, displaySize: "medium" };
    var args = { widgetParameter: "", queryParameters: {}, text: "" };

    global.__run = function (source, contextJson) {
        try {
            ctx = JSON.parse(contextJson);
        } catch (e) {
            finish(e);
            return;
        }
        rootWidget = null;
        logs = [];
        finished = false;
        _deviceCache.value = null;

        config = {
            widgetFamily: ctx.family || "medium",
            runsInApp: !!ctx.runsInApp,
            displaySize: ctx.family || "medium"
        };
        args = {
            widgetParameter: ctx.parameter || "",
            queryParameters: {},
            text: ""
        };
        global.args = args;
        global.config = config;

        var body = '"use strict";\nreturn (async () => {\n' + source + '\n})();';
        var runner;
        try {
            runner = new Function("args", "config", body);
        } catch (e) {
            finish(e);
            return;
        }

        Promise.resolve()
            .then(function () { return runner(args, config); })
            .then(function () { finish(null); })
            .catch(function (e) { finish(e); });
    };

    global.__scriptableVersion = "1.0";

    /* Export the public API to the page. */
    global.Color = Color;
    global.Font = Font;
    global.Size = Size;
    global.Point = Point;
    global.Rect = Rect;
    global.ListWidget = ListWidget;
    global.WidgetStack = WidgetStack;
    global.WidgetText = WidgetText;
    global.WidgetImage = WidgetImage;
    global.WidgetSpacer = WidgetSpacer;
    global.Image = Image;
    global.Request = Request;
    global.FileManager = FileManager;
    global.Alert = Alert;
    global.Notification = Notification;
    global.Device = Device;
    global.UUID = UUID;
    global.Pasteboard = Pasteboard;
    global.Keychain = Keychain;
    global.URLScheme = URLScheme;
    global.Script = Script;
    global.console = console;
    global.args = args;
    global.config = config;
})(window);
