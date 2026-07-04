MT_GUI {
	/*

	Every single GUI that is either going to be assignable to a HID interface
	(or LFO, etc.) *or* should be saveable needs to be a subclass of MT_GUI

	*/
	var <>gui,
	<assignmentButton,
	<synthParamTarget,
	<address,
	<>parent,
	<>identifier,
	<>isStateLoadable = true,
	<>isSystemLoadable = true;

	*canAssociateWithControlBus {
		arg g;
		^g.isKindOf(MT_Toggle).or(g.isKindOf(MT_Handle));
	}

	saveToParent {
		arg p, id;
		parent = p;
		identifier = id.asSymbol;
		address = (parent.recurseAddress ++ "/" ++ identifier).asSymbol;
		parent.addSaveItem(identifier,this);
	}

	createAssignmentButton {
		arg viewParent, bounds;
		assignmentButton = AssignmentButton(this,viewParent,bounds);
		^assignmentButton;
	}

	maxHeight_  {
		arg mh;
		gui.maxHeight_(mh);
	}

	minHeight_  {
		arg mh;
		gui.minHeight_(mh);
	}

	maxWidth_ {
		arg mw;
		gui.maxWidth_(mw);
	}

	minWidth_ {
		arg mw;
		gui.minWidth_(mw);
	}

	asView {
		^gui.asView;
	}

	loadWinBounds { /* dummy method to allow for polymorphism */ }
}

MT_Handle : MT_GUI {
	var <>matched = false, <labelView, <>controlSpec;

	init_mt_handle {
		arg controlSpec_, synthParamTarget_, label, action;

		controlSpec = controlSpec_ ? nil.asSpec;

		synthParamTarget = synthParamTarget_ ? SynthParamTarget();

		if(action.isNil){
			if(synthParamTarget.bus.notNil){
				action = { arg h; synthParamTarget.bus.set(h.value) };
			}{
				"% action is nil and SynthParamTarget is nil, address: %".format(thisMethod,address).warn;
			};
		};

		if(label.notNil){
			labelView = StaticText().string_(label);
		};

		gui = NumberBox()
		.scroll_step_(controlSpec.step)
		.clipLo_( min(controlSpec.minval,controlSpec.maxval) )
		.clipHi_( max(controlSpec.minval,controlSpec.maxval) );

		^action;
	}

	initialValueAndAction {
		arg initVal, initAction;
		this.value_(initVal ? 0);
		if(initAction){gui.valueAction_(gui.value)};
	}

	value_ {
		arg val;
		gui.value_(val);
	}

	valueNormalized_ {
		arg val;
		gui.value_(controlSpec.map(val))
	}

	value {
		^gui.value;
	}

	valueAction_ {
		arg val, mode;
		mode.switch(
			StateSaver.stateLoad,{
				if(isStateLoadable){
					gui.valueAction_(val);
					matched = false;
				}
			},
			StateSaver.systemLoad,{
				if(isSystemLoadable){
					gui.valueAction_(val);
					matched = false;
				}
			},
			StateSaver.active,{
				if(matched){
					gui.valueAction_(val);
				}{
					this.checkForMatchNormalized(controlSpec.unmap(val));
				}
			},
			{ Error("% StateSaver mode % not recognized".format(thisMethod,mode)).throw }
		)


	}

	valueActionNormalized_ {
		arg val, mode;
		this.valueAction_(controlSpec.map(val),mode);
	}

	checkForMatchNormalized {
		arg val;
		matched = (val > (controlSpec.unmap(gui.value) - 0.03)) && (val < (controlSpec.unmap(gui.value) + 0.03));

		if(matched){
			gui.valueAction_(controlSpec.map(val));
		}
	}

	background_ {
		arg color;
		labelView !? (_.background_(color));
	}

	save {
		var dict = IdentityDictionary.new;

		dict[\value] = this.value;
		dict[\controlSpec] = this.controlSpec;

		^dict;
	}

	load {
		arg dict, mode;
		if(mode == StateSaver.systemLoad){
			this.controlSpec_(dict[\controlSpec]);
		};
		this.valueAction_(dict[\value],mode);
	}

	randomize {
		this.valueAction_(controlSpec.map(rrand(0.0,1.0)),StateSaver.active);
	}
}

MT_NumberBox : MT_Handle {

	*new {
		arg parent,
		label,
		controlSpec,
		action,
		initVal,
		initAction=false,
		synthParamTarget,
		identifier;

		^super.new.init(
			parent,
			label,
			controlSpec,
			action,
			initVal,
			initAction,
			synthParamTarget,
			identifier
		);
	}

	init {
		arg parent_,
		label,
		controlSpec_,
		action,
		initVal,
		initAction,
		synthParamTarget_,
		identifier;

		identifier = identifier ? label;
		this.saveToParent(parent_,identifier.asSymbol);

		action = this.init_mt_handle(controlSpec_,synthParamTarget_,label,action);

		gui.action_{ action.(this) };

		this.initialValueAndAction(initVal,initAction);
	}

	value_ {
		arg val;
		gui.value_(val);
	}

	valueNormalized_ {
		arg val;
		gui.value_(controlSpec.map(val));
	}

	asView {
		if(labelView.notNil){
			^HLayout(labelView,gui);
		}{
			^gui;
		}
	}

	visible {
		arg bool;
		gui.visible_(bool);
		labelView !? (_.visible_(bool));
		assignmentButton !? (_.visible_(bool));
	}
}


MT_Slider : MT_Handle {
	var <sliderView, layout;

	*new {
		arg parent,
		label,
		controlSpec,
		action,
		initVal,
		initAction=false,
		layout='horz',
		synthParamTarget,
		identifier;

		^super.new.init(
			parent,
			label,
			controlSpec,
			action,
			initVal,
			initAction,
			layout,
			synthParamTarget,
			identifier
		);
	}

	init {
		arg parent_,
		label,
		controlSpec_,
		action,
		initVal,
		initAction,
		layout_,
		synthParamTarget_,
		identifier;

		identifier = identifier ? label;
		layout = layout_;

		this.saveToParent(parent_,identifier.asSymbol);
		action = this.init_mt_handle(controlSpec_,synthParamTarget_,label,action);

		gui.action_{
			arg nb;
			sliderView.value_(controlSpec.unmap(nb.value));
			action.(this);
		};

		sliderView = Slider()
		.action_{
			arg sl;
			gui.valueAction_(controlSpec.map(sl.value));
		};

		this.initialValueAndAction(initVal,initAction);
	}

	value_ {
		arg val;
		gui.value_(val);
		sliderView.value_(controlSpec.unmap(val));
	}

	valueNormalized_ {
		arg val;
		gui.value_(controlSpec.map(val));
		sliderView.value_(val);
	}

	asView {
		layout.switch(
			\horz,{
				sliderView.orientation = 'horizontal';
				labelView.align = 'left';
				^HLayout(labelView,sliderView,gui).spacing_(0).margins_(0);
			},
			\vert,{
				sliderView.orientation = 'vertical';
				labelView.align = \center;
				^VLayout(labelView,sliderView,gui);
			},
			{
				Error("% layout % not understood".format(thisMethod,layout)).throw;
			}
		)
	}

	visible {
		arg bool;
		gui.visible_(bool);
		labelView !? (_.visible_(bool));
		sliderView.visible_(bool);
		assignmentButton !? (_.visible_(bool));
	}

	maxHeight_ {
		arg mh;
		gui.maxHeight_(mh);
		labelView.maxHeight_(mh);
		sliderView.maxHeight_(mh);
	}

	minHeight_ {
		arg mh;
		gui.minHeight_(mh);
		labelView.minHeight_(mh);
		sliderView.minHeight_(mh);
	}

	maxWidth_ {
		arg mw;
		gui.maxWidth_(mw);
		labelView.maxWidth_(mw);
		sliderView.maxWidth_(mw);
	}

	minWidth_ {
		arg mw;
		gui.minWidth_(mw);
		labelView.minWidth_(mw);
		sliderView.minWidth_(mw);
	}
}

MT_ButtonUser : MT_GUI {
	/*
	this is just a super class for MT_Button and MT_Toggle because they both
	*use* the native *Button* class
	*/

	maxWidth_ {
		arg mw;
		gui.maxWidth_(mw);
	}

	background_ {
		arg color;
		gui.background_(color);
	}

	visible {
		arg bool;
		gui.visible_(bool);
		assignmentButton !? (_.visible_(bool));
	}

	mouseDownAction_ {
		arg mda;
		gui.mouseDownAction_(mda);
	}

	mouseUpAction_ {
		arg mua;
		gui.mouseUpAction_(mua);
	}
}

MT_Toggle : MT_ButtonUser {

	*new {
		arg parent, identifier, states, action, synthParamTarget, initState, initAction = false;

		if(states.size < 2){
			"% This button has less than 2 states, so it can't be a toggle.".format(thisMethod).error;
		}{
			^super.new.init(parent, identifier, states, action, synthParamTarget, initState, initAction);
		};
	}

	init {
		arg parent_, identifier_, states, action, synthParamTarget_, initState, initAction;

		this.saveToParent(parent_,identifier_);

		synthParamTarget = synthParamTarget_ ? SynthParamTarget();

		if(action.isNil){
			if(synthParamTarget.bus.notNil){
				action = { arg t; synthParamTarget.bus.set(t.value) };
			}{
				"% % action is nil and synthParamTarget.bus is nil".format(thisMethod,address).warn;
			}
		};

		gui = Button().states_(states).action_{ action.(this) };

		if(initState.notNil){
			gui.value_(initState);
		};

		if(initAction){
			gui.valueAction_(gui.value);
		}
	}

	value_ {
		arg value;
		gui.value_(value.round);
	}

	value {
		^gui.value;
	}

	valueAction_ {
		arg val, mode;

		mode.switch(
			StateSaver.stateLoad, { if(isStateLoadable){  gui.valueAction_(val); } },
			StateSaver.systemLoad,{ if(isSystemLoadable){ gui.valueAction_(val); } },
			StateSaver.active,    { gui.valueAction_(val) },
			{ Error("% StateSaver mode % not recognized".format(thisMethod,mode)).throw }
		);
	}

	save {
		^this.value;
	}

	load {
		arg val, mode;
		mode.switch(
			StateSaver.stateLoad, { if(isStateLoadable){  this.valueAction_(val,mode) } },
			StateSaver.systemLoad,{ if(isSystemLoadable){ this.valueAction_(val,mode) } },
			StateSaver.active,    { this.valueAction_(val,mode); },
			{ Error("% StateSaver mode % not recognized".format(thisMethod,mode)).throw }
		);
	}
}

MT_Button : MT_ButtonUser {

	*new {
		arg parent, identifier, state, action; // parent = saverParent
		^super.new.init(parent, identifier, state, action);
	}

	init {
		arg parent_, identifier_, state, action;

		this.saveToParent(parent_, identifier_);

		gui = Button().states_([state]).action_({action.(this)});
	}

	doAction {
		defer{
			gui.valueAction_(0);
		}
	}

	synthParamTarget {
		"% This is a Button and therefore has no SynthParamTarget associated with it.".format(thisMethod).warn;
	}

	save {
		^"MT_Button has nothing to save. Identifier: %".format(identifier);
	}
	load {
		arg dict;
	}
}

MT_OpenDialogButton : MT_ButtonUser {
	var path, okFunc;

	value {
		^path;
	}

	valueAction_ {
		arg val, mode;
		mode.switch(
			StateSaver.stateLoad, { if(isStateLoadable){  path = val; okFunc.(path); } },
			StateSaver.systemLoad,{ if(isSystemLoadable){ path = val; okFunc.(path); } },
			StateSaver.active,    { path = val; okFunc.(path);},
			{ Error("% StateSaver mode % not recognized".format(thisMethod,mode)).throw }
		);
	}

	*new {
		arg parent, identifier, state, okFunc, cancelFunc, multipleSelection = false,defaultPath;
		^super.new.init(parent,identifier,state, okFunc, cancelFunc, multipleSelection,defaultPath);
	}

	init {
		arg parent, identifier, state, okFunc_, cancelFunc,multipleSelection = false,defaultPath;

		okFunc = okFunc_;

		this.saveToParent(parent, identifier.asSymbol);

		gui = Button().states_([state]).action_({
			Dialog.openPanel({
				arg p;
				this.valueAction_(p,StateSaver.active);
			}, cancelFunc,multipleSelection,defaultPath);
		});
	}

	save {
		^path;
	}

	load {
		arg val, mode;
		this.valueAction_(val,mode);
	}
}

MT_PopUpMenu : MT_GUI {

	*new {
		arg parent, identifier, items, action;
		^super.new.init(parent,identifier,items,action);
	}

	init {
		arg parent, identifier, items, action;
		this.saveToParent(parent,identifier.asSymbol);
		gui = PopUpMenu()
		.items_(items)
		.action_({action.(this)});
	}

	value {
		^gui.value;
	}

	value_ {
		arg i;
		gui.value_(i);
	}

	valueAction_ {
		arg val, mode;

		if(val < gui.items.size){
			mode.switch(
				StateSaver.stateLoad, { if(isStateLoadable){  gui.valueAction_(val); } },
				StateSaver.systemLoad,{ if(isSystemLoadable){ gui.valueAction_(val); } },
				StateSaver.active,    { gui.valueAction_(val) },
				{ Error("% StateSaver mode % not recognized".format(thisMethod,mode)).throw }
			);
		}{
			"% value (%) out of range, not valueAction_-ing anything.".format(thisMethod,val).warn;
		};
	}

	item {
		^gui.item;
	}

	items {
		^gui.items;
	}

	save {
		^gui.value;
	}

	load {
		arg val, mode;
		this.valueAction_(val,mode);
	}

	randomize {
		this.valueAction_(rrand(0,gui.items.size-1),StateSaver.active);
	}
}

MT_DragSink : MT_GUI {

	*new {
		arg parent, identifier, action;
		^super.new.init(parent,identifier,action);
	}

	object {
		^gui.object;
	}

	string_ {
		arg str;
		gui.string_(str);
	}

	init {
		arg parent, identifier, action;
		this.saveToParent(parent,identifier.asSymbol);
		gui = DragSink().action_{ arg ds; action.(this) };
	}

	save {
		^gui.object;
	}

	load {
		arg obj, mode;

		mode.switch(
			StateSaver.stateLoad, { if(isStateLoadable){
				gui.object = obj;
				gui.doAction;
			} },
			StateSaver.systemLoad,{ if(isSystemLoadable){
				gui.object = obj;
				gui.doAction;
			} },
			StateSaver.active,    {
				gui.object = obj;
				gui.doAction;
			},
			{ Error("% StateSaver mode % not recognized".format(thisMethod,mode)).throw }
		);
	}
}

MT_TextField : MT_GUI {

	*new {
		arg parent, identifier, action;
		^super.new.init(parent,identifier,action);
	}

	init {
		arg parent, identifier, action;
		this.saveToParent(parent,identifier.asSymbol);
		gui = TextField().action_{action.(this)};
	}

	save {
		^gui.string;
	}

	load {
		arg str, mode;
		mode.switch(
			StateSaver.stateLoad, { if(isStateLoadable){  gui.string = str; } },
			StateSaver.systemLoad,{ if(isSystemLoadable){ gui.string = str; } },
			StateSaver.active,    { gui.string = str },
			{ Error("% StateSaver mode % not recognized".format(thisMethod,mode)).throw }
		);
	}

	valueAction_ {
		arg str;
		gui.string_(str);
	}

	value {
		^gui.string;
	}
}
