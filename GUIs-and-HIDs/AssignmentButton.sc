AssignmentButton {
	var button;

	*new {
		arg gui, viewParent, bounds;
		^super.new.init(gui,viewParent, bounds);
	}

	init {
		arg gui, viewParent, bounds;

		bounds = bounds ? Rect(0,0,20,20);

		// button = Button(viewParent,bounds)
		button = Button()
		.mouseDownAction_({
			arg b, x, y, mod, buttonNumber, clickCount;
			buttonNumber.switch(
				0,{ // left click
					mod.switch(
						0,{
							// NOTHING HELD = REQUEST A HID
							HIDManager.hidRequestedFor(gui.address);
						},
						262144,{
							// control was held:
						},
						131072,{
							// SHIFT WAS HELD = CLEAR ANY ASSIGNMENT
							HIDManager.clearAllHIDAssignments(gui.address); // this is the gui address
							ModulationManager.remove(gui.address);
						},
						524288,{
							// ALT WAS HELD = REQUEST LFO
							fork({
								ModulationManager.add(gui.address);
							},AppClock);
						},
						655360,{
							// shift and alt were held
						}
					);
				},
				1,{
					// right click
					HIDManager.showAllHIDsFor(gui.address);
			});
		});

		this.setState(false); // this is needed so we see the "A"

		button.beginDragAction_({gui.address});

		HIDManager.addGui(gui.address,gui);
	}

	setState {
		arg bool; // true = blue (is assigned), false = gray (is not assigned)
		this.setColor([Color.new255(226,226,226),Color.cyan][bool.asInteger]);
	}

	setColor {
		arg color;
		button.states_([["A",Color.black,color]]);
	}

	asView {
		^button;
	}

	maxWidth_ {
		arg mw;
		button.maxWidth_(mw);
	}

	minWidth_ {
		arg mw;
		button.minWidth_(mw);
	}

	maxHeight_ {
		arg mh;
		button.maxHeight_(mh);
	}

	minHeight_ {
		arg mh;
		button.minHeight_(mh);
	}

	fixedWidth_ {
		arg mw;
		button.fixedWidth_(mw);
	}
}