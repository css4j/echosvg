/*

   See the NOTICE file distributed with this work for additional
   information regarding copyright ownership.

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.

 */
package io.sf.carte.echosvg.transcoder.impl;

import java.io.IOException;
import java.io.StringReader;

import org.w3c.css.om.unit.CSSUnit;
import org.w3c.dom.DOMException;

import io.sf.carte.doc.style.css.CSSExpressionValue;
import io.sf.carte.doc.style.css.CSSMathFunctionValue;
import io.sf.carte.doc.style.css.CSSTypedValue;
import io.sf.carte.doc.style.css.CSSValue.CssType;
import io.sf.carte.doc.style.css.nsac.CSSParseException;
import io.sf.carte.doc.style.css.nsac.LexicalUnit;
import io.sf.carte.doc.style.css.parser.CSSParser;
import io.sf.carte.doc.style.css.property.Evaluator;
import io.sf.carte.doc.style.css.property.StyleValue;
import io.sf.carte.doc.style.css.property.ValueFactory;
import io.sf.carte.doc.style.css.property.ValueList;
import io.sf.carte.echosvg.anim.dom.SVGGeometryProperty;
import io.sf.carte.echosvg.anim.dom.SVGOMDocument;
import io.sf.carte.echosvg.anim.dom.SVGOMSVGElement;
import io.sf.carte.echosvg.bridge.BridgeContext;
import io.sf.carte.echosvg.css.engine.CSSEngine;
import io.sf.carte.echosvg.css.engine.SVGCSSEngine;
import io.sf.carte.echosvg.css.engine.StyleMap;
import io.sf.carte.echosvg.css.engine.value.Value;
import io.sf.carte.echosvg.css.engine.value.ValueManager;
import io.sf.carte.echosvg.transcoder.TranscoderException;
import io.sf.carte.echosvg.util.CSSConstants;
import io.sf.carte.echosvg.util.SVGConstants;

/**
 * Helper methods for SVG sizing.
 */
public class SizingHelper {

	// Prevent instantiation
	private SizingHelper() {
		super();
	}

	/**
	 * Apply the CSS context rules.
	 * <p>
	 * See <a href="https://svgwg.org/specs/integration/#svg-css-sizing">Sizing SVG
	 * content in CSS context</a>.
	 * </p>
	 * <p>
	 * To resolve 'auto' value on ‘svg’ element if the ‘viewBox’ attribute is not
	 * specified:
	 * </p>
	 * <ul>
	 * <li>Use author specified width and height ‘svg’ element attributes.</li>
	 * <li>If any of the sizing attributes are missing, resolve the missing ‘svg’
	 * element width to '300px' and missing height to '150px' (using CSS 2.1
	 * replaced elements size calculation).</li>
	 * </ul>
	 * <p>
	 * To resolve 'auto' value on ‘svg’ element if the ‘viewBox’ attribute is
	 * specified:
	 * </p>
	 * <ul>
	 * <li>Use the ‘viewBox’ attribute to calculate the intrinsic aspect ratio of
	 * the ‘svg’ element.</li>
	 * <li>If the width or height attributes are not specified - keep not specified
	 * width or height as 'auto'.</li>
	 * </ul>
	 * 
	 * @param svgRoot the outer svg element.
	 * @param ctx     the bridge context.
	 */
	public static void defaultDimensions(SVGOMSVGElement svgRoot, BridgeContext ctx) {
		String width = svgRoot.getAttribute(SVGConstants.SVG_WIDTH_ATTRIBUTE).trim();
		String height = svgRoot.getAttribute(SVGConstants.SVG_HEIGHT_ATTRIBUTE).trim();
		if (width.isEmpty() || CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(width)) {
			SVGOMDocument doc = (SVGOMDocument) svgRoot.getOwnerDocument();
			ctx.initializeDocument(doc);
			CSSEngine eng = doc.getCSSEngine();
			StyleMap sm = eng.getCascadedStyleMap(svgRoot, null);
			svgRoot.setComputedStyleMap(null, sm);
			Value v = sm.getValue(SVGCSSEngine.WIDTH_INDEX);
			if (v != null) {
				v = ((SVGGeometryProperty) svgRoot.getWidth()).computeValue(sm);
				if (v != null) {
					width = v.getCssText();
				}
			}
		}
		if (height.isEmpty() || CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(height)) {
			StyleMap sm;
			SVGOMDocument doc = (SVGOMDocument) svgRoot.getOwnerDocument();
			CSSEngine eng = doc.getCSSEngine();
			if (eng == null) {
				ctx.initializeDocument(doc);
				eng = doc.getCSSEngine();
				sm = eng.getCascadedStyleMap(svgRoot, null);
				svgRoot.setComputedStyleMap(null, sm);
			} else {
				sm = svgRoot.getComputedStyleMap(null);
			}
			Value v = sm.getValue(SVGCSSEngine.HEIGHT_INDEX);
			if (v != null) {
				v = ((SVGGeometryProperty) svgRoot.getHeight()).computeValue(sm);
				if (v != null) {
					height = v.getCssText();
				}
			}
		}

		if (width.isEmpty() || CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(width)) {
			defaultWidth(svgRoot, height);
		}

		if (height.isEmpty() || CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(height)) {
			String viewBox = svgRoot.getAttribute(SVGConstants.SVG_VIEW_BOX_ATTRIBUTE);
			if (viewBox.isBlank()) {
				setDummyAttribute(svgRoot, SVGConstants.SVG_HEIGHT_ATTRIBUTE,
						SVGCSSEngine.HEIGHT_INDEX, "150px");
			}
		}
	}

	private static void defaultWidth(SVGOMSVGElement svgRoot, String height) {
		String viewBox = svgRoot.getAttribute(SVGConstants.SVG_VIEW_BOX_ATTRIBUTE);
		String width;
		if (viewBox.isBlank()) {
			width = "300px";
		} else if (!height.isEmpty() && !CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(height)) {
			try {
				float ratio = computeAspectRatio(viewBox);
				float fh = lengthValue(height);
				if (!Float.isNaN(ratio) && !Float.isNaN(fh)) {
					width = Float.toString(ratio * fh);
				} else {
					width = "300px";
				}
			} catch (TranscoderException e) {
				// Leave as it is, maybe the value has to be computed
				return;
			} catch (Exception e) {
				// Any other exception: set to 300
				width = "300px";
			}
		} else {
			return;
		}

		setDummyAttribute(svgRoot, SVGConstants.SVG_WIDTH_ATTRIBUTE, SVGCSSEngine.WIDTH_INDEX,
				width);
	}

	private static void setDummyAttribute(SVGOMSVGElement svgRoot, String attrName,
			int propertyIndex, String value) {
		svgRoot.setAttributeNS(null, attrName, value);

		// Update the style map
		LexicalUnit lu;
		try {
			lu = new CSSParser().parsePropertyValue(new StringReader(value));
		} catch (CSSParseException | IOException e) {
			return;
		}
		SVGOMDocument doc = (SVGOMDocument) svgRoot.getOwnerDocument();
		CSSEngine eng = doc.getCSSEngine();
		ValueManager vm = eng.getValueManagers()[propertyIndex];
		Value v = vm.createValue(lu, eng);
		StyleMap sm = svgRoot.getComputedStyleMap(null);
		sm.putValue(propertyIndex, v);
		sm.putMask(propertyIndex, StyleMap.NON_CSS_ORIGIN);
	}

	static float computeAspectRatio(String viewBox) throws DOMException {
		ValueFactory factory = new ValueFactory();
		StyleValue value = factory.parseProperty(viewBox);
		float[] numbers = new float[4];
		if (!computeRectangle(value, numbers)) {
			throw new DOMException(DOMException.SYNTAX_ERR, "Wrong viewBox attribute.");
		}
		return numbers[2] / numbers[3];
	}

	private static boolean computeRectangle(StyleValue value, float[] numbers) throws DOMException {
		if (value.getCssValueType() != CssType.LIST) {
			return false;
		}
		ValueList list = (ValueList) value;
		if (list.getLength() != 4) {
			return false;
		}

		for (int i = 0; i < 4; i++) {
			StyleValue item = list.item(i);
			if (item.getCssValueType() != CssType.TYPED) {
				return false;
			}
			CSSTypedValue typed;
			switch (item.getPrimitiveType()) {
			case NUMERIC:
				typed = (CSSTypedValue) item;
				if (typed.getUnitType() != CSSUnit.CSS_NUMBER) {
					return false;
				}
				break;
			case EXPRESSION:
				Evaluator eval = new Evaluator(CSSUnit.CSS_NUMBER);
				typed = eval.evaluateExpression((CSSExpressionValue) item);
				if (typed.getUnitType() != CSSUnit.CSS_NUMBER) {
					return false;
				}
				break;
			case MATH_FUNCTION:
				eval = new Evaluator(CSSUnit.CSS_NUMBER);
				typed = eval.evaluateFunction((CSSMathFunctionValue) value);
				if (typed.getUnitType() != CSSUnit.CSS_NUMBER) {
					return false;
				}
			default:
				return false;
			}
			numbers[i] = typed.getFloatValue(CSSUnit.CSS_NUMBER);
		}
		return true;
	}

	static float lengthValue(String number) throws TranscoderException, DOMException {
		ValueFactory factory = new ValueFactory();
		StyleValue value = factory.parseProperty(number);

		if (value.getCssValueType() != CssType.TYPED) {
			throw new TranscoderException("Leave value unchanged.");
		}

		CSSTypedValue typed;
		switch (value.getPrimitiveType()) {
		case NUMERIC:
			typed = (CSSTypedValue) value;
			break;
		case EXPRESSION:
			Evaluator eval = new Evaluator(CSSUnit.CSS_NUMBER);
			typed = eval.evaluateExpression((CSSExpressionValue) value);
			break;
		case MATH_FUNCTION:
			eval = new Evaluator(CSSUnit.CSS_NUMBER);
			typed = eval.evaluateFunction((CSSMathFunctionValue) value);
			break;
		default:
			throw new DOMException(DOMException.SYNTAX_ERR, "Wrong dimension.");
		}

		if (typed.getUnitType() != CSSUnit.CSS_NUMBER) {
			if (CSSUnit.isRelativeLengthUnitType(typed.getUnitType())) {
				throw new TranscoderException("Leave value unchanged.");
			}
			// Either an absolute length or a wrong value
			return typed.getFloatValue(CSSUnit.CSS_PX);
		}

		return typed.getFloatValue();
	}

}
