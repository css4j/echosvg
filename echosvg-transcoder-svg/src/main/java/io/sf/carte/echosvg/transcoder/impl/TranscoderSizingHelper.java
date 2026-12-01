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

import io.sf.carte.doc.dom.DOMElement;
import io.sf.carte.doc.style.css.om.ComputedCSSStyle;
import io.sf.carte.doc.style.css.property.StyleValue;
import io.sf.carte.echosvg.transcoder.TranscoderException;
import io.sf.carte.echosvg.util.CSSConstants;
import io.sf.carte.echosvg.util.SVGConstants;

/**
 * Helper methods for SVG sizing with the transcoder helper.
 */
public class TranscoderSizingHelper {

	// Prevent instantiation
	private TranscoderSizingHelper() {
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
	 */
	public static void defaultDimensions(DOMElement svgRoot) {
		String width = svgRoot.getAttribute(SVGConstants.SVG_WIDTH_ATTRIBUTE).trim();
		String height = svgRoot.getAttribute(SVGConstants.SVG_HEIGHT_ATTRIBUTE).trim();
		if (width.isEmpty() || CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(width)) {
			ComputedCSSStyle style = svgRoot.getComputedStyle(null);
			StyleValue val = style.getCSSValue(SVGConstants.SVG_WIDTH_ATTRIBUTE);
			String s;
			if (val != null
					&& !CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(s = val.getCssText())) {
				width = s;
			}
		}
		if (height.isEmpty() || CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(height)) {
			ComputedCSSStyle style = svgRoot.getComputedStyle(null);
			StyleValue val = style.getCSSValue(SVGConstants.SVG_HEIGHT_ATTRIBUTE);
			String s;
			if (val != null
					&& !CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(s = val.getCssText())) {
				height = s;
			}
		}

		if (width.isEmpty() || CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(width)) {
			defaultWidth(svgRoot, height);
		}

		if (height.isEmpty() || CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(height)) {
			String viewBox = svgRoot.getAttribute(SVGConstants.SVG_VIEW_BOX_ATTRIBUTE);
			if (viewBox.isBlank()) {
				svgRoot.setAttributeNS(null, SVGConstants.SVG_HEIGHT_ATTRIBUTE, "150px");
			}
		}
	}

	private static void defaultWidth(DOMElement svgRoot, String height) {
		String viewBox = svgRoot.getAttribute(SVGConstants.SVG_VIEW_BOX_ATTRIBUTE);
		String width;
		if (viewBox.isBlank()) {
			width = "300px";
		} else if (!height.isEmpty() && !CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(height)) {
			try {
				float ratio = SizingHelper.computeAspectRatio(viewBox);
				float fh = SizingHelper.lengthValue(height);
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

		svgRoot.setAttributeNS(null, SVGConstants.SVG_WIDTH_ATTRIBUTE, width);
	}

}
