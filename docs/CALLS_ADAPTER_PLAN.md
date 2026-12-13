# محوّل المكالمات — خطة التنفيذ

الواجهة موجودة في `ui/calls/CallsGateway.kt` والشاشات بتقرا منها. الناقص هو التنفيذ الحقيقي فوق
`ApiClient`. الخطة دي مكتوبة عشان الشغل ما يضيعش لو اتقطع في نصه.

## قاعدة واحدة تحكم كل حاجة

**ما ينفعش يتعمل `ApiClient` تاني.** `RamadanPlusData.http()` بيقول بالحرف إن عميل تاني بياخد قفل
تجديد توكن لوحده، واتنين بيتسابقوا على التجديد بيبطّلوا جلسة الجهاز كلها. فالمحوّل لازم يشتغل على
نفس العميل اللي بيشتغل عليه الشات.

## الخطوات، بالترتيب

1. `data/api/CallsApi.kt` — واجهة بأشكال طبقة البيانات (`CallRecord`, `RelayRecord`, `CallPageRecord`)
   وكل مسار من §6f: `POST /calls`, `POST /calls/{id}/answer|signal|decline|end|relay`,
   `GET /calls/{id}`, `GET /calls?limit=50`. الافتراضي في الواجهة بيرجّع `NotConfigured` عشان أي
   بناء مش متوصّل يفشل بصوت عالي.
2. `data/http/HttpCallsApi.kt` — التنفيذ على `ApiClient` (`get`/`post`)، وقراءة الـJSON بـ
   `JsonValue` زي باقي الـAPIs.
3. `RamadanPlusData`: `val calls: CallsApi` بپارامتر افتراضي، و`http()` بيعدّي `HttpCallsApi(client)`
   على نفس العميل.
4. `ui/calls/HttpCallsGateway.kt`: `CallsGateway` فوق `CallsApi`، بيحوّل `CallRecord` لـ`CallInfo`.
   `events()` تفضل `emptyFlow()` لحد ما يبقى فيه عميل WebSocket، والمكان ده بالظبط هو اللي يتغيّر فيه.
5. `AppDeps.calls(context)` وتوصيله في الـNavHost بدل الافتراضي `NotConnectedCalls`.

## السوكِت

`GET /v1/ws?token=…` و`/relay/ws?token=…` مش موجودين في العميل خالص. الأحداث في `CallEvent` جاهزة
(`call.ringing`, `call.answered`, `call.signal`, `call.declined`, `call.ended`, `call.missed`,
`call.relay`) ومحتاجة قارئ واحد يفتح الاتصال ويحوّل كل إطار لحدث. لحد ما ده يحصل، أي مكالمة
هتشتغل بالـHTTP بس، والشاشة اللي بتستنى رنة مش هترن من غير الپوش — وده اللي لازم يتقال لأحمد لو
اتسأل عن المكالمات في النسخة دي.
