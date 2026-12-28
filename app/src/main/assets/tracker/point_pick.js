// Point-pick selector capture at viewport coordinates (/*POINT_X*/, /*POINT_Y*/).
var x = /*POINT_X*/;
var y = /*POINT_Y*/;
var target = document.elementFromPoint(x, y);
while (target && target.shadowRoot && target.shadowRoot.elementFromPoint) {
  var inner = target.shadowRoot.elementFromPoint(x, y);
  if (!inner || inner === target) break;
  target = inner;
}
if (!target) {
  return null;
}

var rawText = tuSiblingCents(target, tuSaleText(target));
var token = tuPriceToken(rawText);
var owner = token ? tuDeepestOwner(target, token) : target;
var finalToken = tuPriceToken(tuSiblingCents(owner, tuSaleText(owner)));
if (!finalToken) {
  return null;
}

var config = tuBuildPriceConfig(owner);
var json = JSON.stringify(config);
tuEmitSelected(json);
return json;
