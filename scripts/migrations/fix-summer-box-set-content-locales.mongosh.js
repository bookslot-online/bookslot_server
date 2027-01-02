/**
 * Fix Summer Box set composition for uk / ru / pl — remove Czech leftovers in non-cs locales.
 * Apply: mongosh "mongodb://localhost:27017/sushiboss" scripts/migrations/fix-summer-box-set-content-locales.mongosh.js
 */
const id = "set_summerBox15kgRollZdarma";

const uk = {
  compositionLines: [
    "рол Philadelphia Masago Teriyaki",
    "рол Mix Chicken",
    "рол Лінивий тунець 4 шт",
    "рол California в кунжуті",
    "рол Philadelphia 4 шт",
    "рол Ліниве курча 4 шт",
    "рол Philadelphia в чорному кунжуті 4 шт",
    "Безкоштовний рол: Лінивий лосось",
  ],
  included: [
    { kind: "CHOPSTICKS", detail: "5 шт" },
    {
      kind: "SIDES",
      detail: "Соєвий соус — 2 шт, маринований імбир — 2 шт, васабі — 2 шт",
    },
    { kind: "ROLLS", detail: "40 шт" },
  ],
};

const ru = {
  compositionLines: [
    "ролл Philadelphia Masago Teriyaki",
    "ролл Mix Chicken",
    "ролл Ленивый тунец 4 шт",
    "ролл California в кунжуте",
    "ролл Philadelphia 4 шт",
    "ролл Ленивая курица 4 шт",
    "ролл Philadelphia в чёрном кунжуте 4 шт",
    "Бесплатный ролл: ленивый лосось",
  ],
  included: [
    { kind: "CHOPSTICKS", detail: "5 шт" },
    {
      kind: "SIDES",
      detail: "Соевый соус — 2 шт, маринованный имбирь — 2 шт, васаби — 2 шт",
    },
    { kind: "ROLLS", detail: "40 шт" },
  ],
};

const pl = {
  compositionLines: [
    "rolka Philadelphia Masago Teriyaki",
    "rolka Mix Chicken",
    "rolka Lazy tuńczyk 4 szt",
    "rolka California w sezamie",
    "rolka Philadelphia 4 szt",
    "rolka Lazy kurczak 4 szt",
    "rolka Philadelphia w czarnym sezamie 4 szt",
    "Darmowa rolka: Lazy łosoś",
  ],
  included: [
    { kind: "CHOPSTICKS", detail: "5 szt" },
    {
      kind: "SIDES",
      detail: "Sos sojowy — 2 szt, marynowany imbir — 2 szt, wasabi — 2 szt",
    },
    { kind: "ROLLS", detail: "40 szt" },
  ],
};

const result = db.shop_products.updateOne(
  { _id: id },
  {
    $set: {
      "setContentByLocale.uk": uk,
      "setContentByLocale.ru": ru,
      "setContentByLocale.pl": pl,
      "names.pl": "Summer Box 1,5 kg + rolka gratis!",
    },
  }
);

print("updated", id, JSON.stringify(result));
