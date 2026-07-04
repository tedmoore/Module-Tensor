MT_Module : StateSaver {
	var index, guis;

	*new {
		arg inBus, outBus, target, parent, action;
		^super.new.init(inBus, outBus, target, parent, action);
	}

	makeGuiList {
		guis = guis ? List.new;
	}

	addSaveItem  {
		arg identifier, item;
		if(item.isKindOf(MT_GUI)){
			this.makeGuiList;
			guis.add(item);
		};
		super.addSaveItem(identifier,item);
	}

	addGui {
		arg gui;
		this.makeGuiList;
		guis.add(gui);
	}

	addSlider {
		arg label, controlSpec, action, initVal = 0, initAction = false, layout = 'horz', synthParamTarget, identifier;

		TypeAssert(label,Symbol);
		TypeAssert(controlSpec,ControlSpec);
		TypeAssert(initVal,Number);
		TypeAssert(initAction,Boolean);
		Assert(layout.isKindOf(Symbol),"% \"layout\" is not of type Symbol. It is: % %".format(thisMethod,layout,layout.class));

		identifier = identifier ? label;

		MT_Slider(
			parent: this,
			label:label,
			controlSpec:controlSpec,
			action: action,
			initVal: initVal,
			initAction: initAction,
			layout: layout,
			synthParamTarget: synthParamTarget,
			identifier:identifier
		);
	}

	*addGuisToList {
		arg guis, layouts;

		layouts = layouts ? List.new;

		guis.do{
			arg gui;

			if(gui.isKindOf(MT_Handle)){
				gui.gui.fixedWidth = 60;
				gui.labelView !? (_.fixedWidth_(60));
			};

			if(gui.isKindOf(MT_GUI)){

				if(gui.assignmentButton.isNil){
					/* If the assignment button is *not* Nil (nb. not what this if statement is
					checking...), this is probably
					because this GUI and it's Assignment button have already been added to the
					Layout in some way. This is mostly likely because it is a "storeRecallButton",
					all of which get added to the "layouts" List above. This if statement is
					checking if the assignment button *is* which suggests that this gui (and
					it's assignment button haven't been added to the layout, so let's do that. */
					layouts.add(HLayout(gui,gui.createAssignmentButton.maxWidth_(20)));
				}

			}{
				/* It's not an MT_GUI. It is probably a StaticText or another kind of
				adjacent View object. Add it to the array so that it will end up in
				the GUI's VLayout. */
				layouts.add(gui);
			};
		};

		^layouts;
	}

	finishGUI {
		var windowName = index !? "%: %".format(index, this.class) ?? this.class.asString;

		// layouts starts with the recall buttons at the top
		var layouts = List.with(this.createRecallButtons);

		layouts = MT_Module.addGuisToList(guis,layouts);

		win = Window(windowName,Rect(0,0,300,0)).userCanClose_(false);
		win.layout = VLayout(*layouts).spacing_(0).margins_(5);

		win.center(300,guis.size  * 20);
		win.front;
	}

	removeAssignmentsFromHIDManager {
		saveItems.keys.do{
			arg id;
			HIDManager.removeGui(id);
		};
	}

	connectWithParent {
		arg parent_;
		parent = parent_;
		index = if(parent.notNil){ parent.cavityIndex }{ nil };
		identifier = this.class;
	}

	save {
		var dict = super.save;
		dict[\class] = this.class;
		^dict;
	}

	visible_ {
		arg bool;
		if(win.notNil){ win.visible_(bool) };
	}
}