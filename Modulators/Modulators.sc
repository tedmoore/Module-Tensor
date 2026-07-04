Modulator : StateSaver {
	const <viewHeight = 140;
	const <viewWidth = 360;
	var <guiAddress,
	color, // the color of the gui (and request button)
	<view, // the view that contains everything in the gui
	modulationManager, // the parent, just what it says
	<activeLayers,
	group,
	cb,
	running = true,
	visible = true,
	synths;

	init_modulator {
		arg guiAddress_, manager_;
		guiAddress = guiAddress_;
		modulationManager = manager_;
		activeLayers = Array.fill(ModuleTensor.numLayers,{false});
		activeLayers[modulationManager.moduleTensor.currentLayer] = true;

		// for StateSaver compatibility
		parent = modulationManager;
		identifier = guiAddress.asString+/+this.class.asString;
	}

	color_ {
		arg col;
		color = col;
		this.updateAssignmentButtonColor(visible);
		view.background_(color);
	}

	updateAssignmentButtonColor {
		arg is_currently_colored;
		if(is_currently_colored){
			HIDManager.guis[guiAddress].assignmentButton.setColor(color);
		}
	}

	createView {
		view = CompositeView(modulationManager.win,Rect(0,0,viewWidth,viewHeight));
		this.color_(Color.rand);
	}

	updateSynthsStates {
		// thisMethod.postln;
		// synths.postln;
		synths.do{
			arg synth, i;
			var bool;
			// "%: %".format(i,synth).postln;
			// "waveform or trigger type value: %".format(saveItems[\waveformOrTriggerType].value).postln;
			bool = (i == saveItems[\waveformOrTriggerType].value) && visible && running;
			// "bool: %".format(bool).postln;
			synth.run(bool);
		};
	}

	pauseButton {
		^HLayout(
			MT_Toggle(
				parent: this,
				identifier: \pause,
				states: [
					["Paused",Color.black,Color.yellow],
					["Running",Color.black,Color.green]
				],
				action: {
					arg b;
					this.run(b.value.asBoolean)
				},synthParamTarget: SynthParamTarget(),
				initState: 1,
				initAction: false
			),
			saveItems[\pause].createAssignmentButton.maxWidth_(20);
		)
	}

	activeLayerButtons {
		var lay = HLayout();

		ModuleTensor.colors[\layers].do{
			arg layer_color, i;
			var dimColor = layer_color.copy.val_(0.3);

			lay.add(
				MT_Toggle(
					parent: this,
					identifier: "layerButton%".format(i).asSymbol,
					states: [
						["",Color.black,dimColor],
						["",Color.black,layer_color]
					],
					action: {
						arg but;
						activeLayers[i] = but.value.asBoolean;
						if(activeLayers.includes(true).not){
							ModulationManager.remove(guiAddress);
						};
					},
					synthParamTarget: SynthParamTarget(),
					initState: activeLayers[i].asInteger,
					initAction: false
				)
			);
		};

		^lay;
	}

	run {
		arg bool;
		running = bool;
		this.updateSynthsStates;
	}

	visible {
		arg bool;
		visible = bool;
		defer{
			this.updateSynthsStates;
			view.visible_(visible);
			this.updateAssignmentButtonColor(visible);
		};
	}

	/*
	The 'updateGui' method is really just for handles and toggles because they
	both have the possibility of using a control bus to send their state to the
	synth being controlled by the gui. if there is a bus being used, then only
	.value_ the gui (since it's value is already going directly to the synth).
	if there is no control bus being used then .valueAction_ the gui so it will
	cause the action of the gui to update the synth that way (or do whatever
	is in that action function--this would be the case if there isn't something
	that the gui needs to change immediately, but maybe just needs to hold a state
	for it to be drawn upon later).
	*/
	updateGui {
		arg v;
		if(HIDManager.guis[guiAddress].synthParamTarget.bus.notNil,{
			defer{HIDManager.guis[guiAddress].value_(v)};
		},{
			defer{HIDManager.guis[guiAddress].valueAction_(v,StateSaver.active)};
		});
	}

	save {
		var dict = super.save;
		dict[\guiAddress] = guiAddress;
		dict[\modulatorType] = this.class;
		dict[\color] = color;
		^dict;
	}

	load {
		arg dict, mode;
		super.load(dict, mode);
		this.color_(dict[\color] ? Color.rand);
	}
}

ModulatorHandle : Modulator {
	const frameRate = 30;
	classvar waveforms;
	var bus, updateGuiRoutine, dp_cb;

	*initClass {

		waveforms = OrderedIdentityDictionary.new;

		waveforms['Sine'] =           {arg f, dp_cb; SinOsc.kr(f)};
		waveforms['Tri'] =            {arg f, dp_cb; LFTri.kr(f)};
		waveforms['Square'] =         {arg f, dp_cb; LFPulse.kr(f,0,0.5,2,-1)};
		waveforms['Saw'] =            {arg f, dp_cb; LFSaw.kr(f)};
		waveforms['InvSaw'] =         {arg f, dp_cb; LFSaw.kr(f,0,-1)};
		waveforms['Noise-Linear'] =   {arg f, dp_cb; LFDNoise1.kr(f).clip(-1.0,1.0)};
		waveforms['Noise-Poly'] =     {arg f, dp_cb; LFDNoise3.kr(f).clip(-1.0,1.0)};
		waveforms['Noise-S&H'] =      {arg f, dp_cb; LFDNoise0.kr(f).clip(-1.0,1.0)};
		waveforms['Lévy-Flight'] =    {arg f, dp_cb; (TRand.kr(-1.0,1.0,Dust.kr(f)).lag(0.04) + LFDNoise1.kr(f * 10,0.1)).fold(-1,1)};
		waveforms['DoublePendulum'] = {
			arg f, dp_cb, g = 2, m1 = 40, m2 = 40, r1 = 100, r2 = 100, throttle = 0.003, dampening = 1;
			var a1, a2, num1, num2, num3, num4, den, a1_a = 0, a2_a = 0, a1_v = 0, a2_v = 0, x1, y1, x2, y2;

			# a1, a2, a1_v, a2_v = In.kr(dp_cb,4);

			num1 = -1 * g * ((2*m1) + m2) * sin(a1);
			num2 = -1 * m2 * g * sin(a1-(2*a2));
			num3 = -2 * sin(a1-a2) * m2;
			num4 = (a2_v.pow(2) * r2) + (a1_v.pow(2) * r1 * cos(a1-a2));
			den = r1 * ((2 * m1) + m2 - (m2 * cos((2*a1)-(2*a2))));
			a1_a = (num1 + num2 + (num3 * num4)) / den;

			num1 = 2 * sin(a1-a2);
			num2 = a1_v.pow(2) * r1 * (m1+m2);
			num3 = g * (m1 + m2) * cos(a1);
			num4 = a2_v.pow(2) * r2 * m2 * cos(a1-a2);
			den = r2 * ((2 * m1) + m2 - (m2 * cos((2*a1)-(2*a2))));
			a2_a = (num1 * (num2 + num3 + num4)) / den;

			a1_a = a1_a * throttle;
			a2_a = a2_a * throttle;

			a1_v = a1_v + a1_a;
			a2_v = a2_v + a2_a;

			a1_v = a1_v * dampening;
			a2_v = a2_v * dampening;

			a1 = a1 + a1_v;
			a2 = a2 + a2_v;

			x1 = r1 * sin(a1);
			y1 = r1 * cos(a1);
			x2 = x1 + (r2 * sin(a2));
			y2 = y1 + (r2 * cos(a2));

			# x2, a1, a2, a1_v, a2_v = Sanitize.kr([x2, a1, a2, a1_v, a2_v]);

			Out.kr(dp_cb,[a1, a2, a1_v, a2_v]);

			x2.linlin(-1 * (r1+r2),r1+r2,-1,1);
		};


	}

	*getSynthDefName {
		arg name;
		^"MT_Modulator_Handle_%".format(name).asSymbol;
	}

	makeSynths {
		synths = waveforms.keys.collect{
			arg waveformName, i;
			var synthDefName = "MT_Modulator_Handle_%_%".format(waveformName,UniqueID.next).asSymbol;
			var synth;
			var def = SynthDef(synthDefName,{
				var sig, freq, min, max;

				# freq, min, max = In.kr(cb,3);

				sig = waveforms[waveformName].(freq,dp_cb);

				// this takes the incoming signal and ranges it between 0 and 1
				// then maps it to the spec in this instance (so we get the curve right!)
				// map = from 0-1 to larger range
				sig = HIDManager.guis[guiAddress].controlSpec.map(sig.linlin(-1.0,1.0,0.0,1.0));

				// then it maps it with the spec in the actual LFO gui (so we can scale it);
				sig = LinLin.kr(sig,HIDManager.guis[guiAddress].controlSpec.minval,HIDManager.guis[guiAddress].controlSpec.maxval,min,max);

				Out.kr(bus,sig);
			});

			synth = Synth.basicNew(synthDefName,group.server);

			def.send(group.server,synth.newMsg(group));

			synth;
		};
	}

	*new {
		arg guiAddress, manager, loadDict, loadMode;
		^super.new.init(guiAddress, manager, loadDict, loadMode);
	}

	init {
		arg guiAddress_, manager_, loadDict, loadMode;
		this.init_modulator(guiAddress_,manager_);
		group = Group(HIDManager.guis[guiAddress].synthParamTarget.synth,\addBefore);
		cb = Bus.control(modulationManager.moduleTensor.server,3);
		dp_cb = Bus.control(modulationManager.moduleTensor.server,4);
		bus = HIDManager.guis[guiAddress].synthParamTarget.bus ? Bus.control(modulationManager.moduleTensor.server);

		group.server.bind{
			this.makeSynths;

			group.server.sync;

			this.createGUI;
			if(loadDict.notNil){ this.load(loadDict,loadMode) };
			this.updateSynthsStates;
		};
	}

	// this class should never call .free on iself, instead it should
	// call ModulationManager.remove with this instance's guiAddress a
	// the argument
	free {
		updateGuiRoutine.stop;
		group.free; // this frees the synths
		cb.free;
		dp_cb.free;
		if(HIDManager.guis[guiAddress].synthParamTarget.bus.isNil){ bus.free };
		view.close;
		HIDManager.guis[guiAddress].assignmentButton.setState(false);
	}

	createGUI {

		// freqSl
		MT_Slider(
			parent: this,
			label: \freq,
			controlSpec: ControlSpec(0.01,20,\exp),
			action: {
				arg nb;
				cb.setAt(0,nb.value);
			},
			initVal: exprand(0.25,4),
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),group);
		).randomize;

		// max NB
		MT_NumberBox(
			parent: this,
			label: \max,
			controlSpec: HIDManager.guis[guiAddress].controlSpec,
			action: {
				arg nb;
				cb.setAt(2,nb.value);
			},
			initVal: HIDManager.guis[guiAddress].controlSpec.maxval,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),group)
		);

		// min NB
		MT_NumberBox(
			parent: this,
			label: \min,
			controlSpec: HIDManager.guis[guiAddress].controlSpec,
			action: {
				arg nb;
				cb.setAt(1,nb.value);
			},
			initVal: HIDManager.guis[guiAddress].controlSpec.minval,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),group)
		);

		saveItems[\min].gui.fixedWidth_(60);
		saveItems[\min].labelView.fixedWidth_(30);
		saveItems[\max].gui.fixedWidth_(60);
		saveItems[\max].labelView.fixedWidth_(30);
		saveItems[\freq].gui.fixedWidth_(60);

		this.createView;

		view.layout = VLayout(

			StaticText().string_(guiAddress).maxHeight_(20),

			HLayout(this.pauseButton,saveItems[\max],saveItems[\max].createAssignmentButton.maxWidth_(20)),

			HLayout(
				MT_PopUpMenu(this,\waveformOrTriggerType,waveforms.keys.asArray,action:{
					dp_cb.setn([rand(-pi/2,pi/2),rand(-pi/2,pi/2),0,0]);
					this.updateSynthsStates;
				}).randomize,
				saveItems[\min],
				saveItems[\min].createAssignmentButton.maxWidth_(20)
			),

			HLayout(saveItems[\freq],saveItems[\freq].createAssignmentButton.maxWidth_(20)),

			this.activeLayerButtons
		);

		updateGuiRoutine = Routine{
			inf.do{

				bus.get({ arg v; this.updateGui(v); });

				frameRate.reciprocal.wait;
			};
		}.play;
	}
}

ModulatorToggle : Modulator {
	const oscAddress = "/modulatorToggle";
	classvar pulseTypes;
	var bus, oscFunc;

	*initClass {
		pulseTypes = OrderedIdentityDictionary.new;

		pulseTypes[\Pulse] = {arg f, pwm; LFPulse.kr(f,width:pwm)};
		pulseTypes[\Dust] = {arg f, pwm; ToggleFF.kr(Dust.kr(f,1,0))};

		pulseTypes.keysValuesDo{
			arg name, func;

			SynthDef(this.getSynthDefName(name),{
				arg replyID, cb, bus;
				var sig, freq, pwm, trig;

				# freq, pwm = In.kr(cb,2);
				sig = func.(freq, pwm);
				trig = Changed.kr(sig);

				SendReply.kr(trig,oscAddress,sig,replyID);
				Out.kr(bus,sig);
			}).add;

		};
	}

	*getSynthDefName {
		arg name;
		^"MT_Modulator_Toggle_%".format(name).asSymbol;
	}

	makeSynths {
		arg replyID;
		synths = pulseTypes.keys.collect{
			arg name;
			Synth(this.class.getSynthDefName(name),[\replyID,replyID,\cb,cb,\bus,bus],group);
		};
	}

	makeResponder {
		arg replyID;
		oscFunc = OSCFunc({
			arg msg;
			if(msg[2] == replyID){
				this.updateGui(msg[3]);
			}
		},oscAddress);
	}

	*new {
		arg guiAddress, manager, loadDict, loadMode;
		^super.new.init(guiAddress, manager, loadDict, loadMode);
	}

	init {
		arg guiAddress_, manager_, loadDict, loadMode;
		var replyID = UniqueID.next;
		this.init_modulator(guiAddress_,manager_);
		group = Group(HIDManager.guis[guiAddress].synthParamTarget.synth,\addBefore);
		cb = Bus.control(modulationManager.moduleTensor.server,2);
		bus = HIDManager.guis[guiAddress].synthParamTarget.bus ? Bus.control(modulationManager.moduleTensor.server);

		group.server.bind{
			this.makeSynths(replyID);
			this.makeResponder(replyID);
			this.createGUI;
			if(loadDict.notNil){ this.load(loadDict, loadMode) };
			group.server.sync;
			this.updateSynthsStates;
		}
	}

	createGUI {

		// freqSl
		MT_Slider(
			parent: this,
			label: \freq,
			controlSpec: ControlSpec(0.01,20,\exp),
			action: {
				arg sl;
				cb.setAt(0,sl.value);
			},
			initVal: exprand(0.25,4),
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),group);
		);

		// PWM
		MT_Slider(
			parent: this,
			label: \PWM,
			controlSpec: nil.asSpec,
			action: {
				arg sl;
				cb.setAt(1,sl.value);
			},
			initVal: 0.5,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),group);
		);

		saveItems[\freq].gui.fixedWidth_(60);
		saveItems[\PWM].gui.fixedWidth_(60);

		this.createView;

		view.layout = VLayout(

			StaticText().string_(guiAddress).maxHeight_(20),

			this.pauseButton,

			MT_PopUpMenu(this,\waveformOrTriggerType,pulseTypes.keys.asArray,{this.updateSynthsStates}),

			HLayout(saveItems[\freq],saveItems[\freq].createAssignmentButton.maxWidth_(20)),
			HLayout(saveItems[\PWM],saveItems[\PWM].createAssignmentButton.maxWidth_(20)),

			this.activeLayerButtons
		);
	}

	// this class should never call .free on iself, instead it should
	// call ModulationManager.remove with this instance's guiAddress a
	// the argument
	free {
		oscFunc.free;
		group.free; // this frees the synths
		cb.free;
		if(HIDManager.guis[guiAddress].synthParamTarget.bus.isNil){bus.free};
		view.close;
		HIDManager.guis[guiAddress].assignmentButton.setState(false);
	}

}

ModulatorButton : Modulator {
	const oscAddress = "/modulatorButton";
	classvar pulseTypes;
	var oscFunc;

	*initClass {
		pulseTypes = OrderedIdentityDictionary.new;

		pulseTypes[\Impulse] = {arg f; Impulse.kr(f)};
		pulseTypes[\Dust] = {arg f; Dust.kr(f)};

		pulseTypes.keysValuesDo{
			arg name, func;

			SynthDef(this.getSynthDefName(name),{
				arg replyID, cb;
				SendReply.kr(func.(In.kr(cb)),oscAddress,replyID:replyID);
				nil;
			}).add;

		};
	}

	*getSynthDefName {
		arg name;
		^"MT_Modulator_Button_%".format(name).asSymbol;
	}

	makeSynths {
		arg replyID;
		synths = pulseTypes.keys.collect{
			arg name, i;
			Synth(this.class.getSynthDefName(name),[\replyID,replyID,\cb,cb],group);
		};
	}

	makeResponder {
		arg replyID;
		oscFunc = OSCFunc({
			arg msg;
			if(msg[2] == replyID){
				HIDManager.guis[guiAddress].doAction;
			}
		},oscAddress);
	}

	*new {
		arg guiAddress, manager, loadDict, loadMode;
		^super.new.init(guiAddress, manager, loadDict, loadMode);
	}

	init {
		arg guiAddress_, manager_, loadDict, loadMode;
		var replyID = UniqueID.next;
		this.init_modulator(guiAddress_,manager_);
		group = Group(manager_.moduleTensor.server);
		cb = Bus.control(modulationManager.moduleTensor.server,1);

		group.server.bind{
			this.makeSynths(replyID);
			this.makeResponder(replyID);
			this.createGUI;
			if(loadDict.notNil){ this.load(loadDict, loadMode) };
			group.server.sync;
			this.updateSynthsStates;
		}
	}

	createGUI {

		// freqSl
		MT_Slider(
			parent: this,
			label: \freq,
			controlSpec: ControlSpec(0.01,20,\exp),
			action: {
				arg sl;
				cb.set(sl.value);
			},
			initVal: exprand(0.25,4),
			initAction: true,
			synthParamTarget: SynthParamTarget(cb,group);
		);

		saveItems[\freq].gui.fixedWidth_(60);

		this.createView;

		view.layout = VLayout(

			StaticText().string_(guiAddress).maxHeight_(20),

			MT_PopUpMenu(this,\waveformOrTriggerType,pulseTypes.keys.asArray,{
				fork({ this.updateSynthsStates },AppClock);
			}),

			this.pauseButton,

			HLayout(saveItems[\freq],saveItems[\freq].createAssignmentButton.maxWidth_(20)),

			this.activeLayerButtons
		);
	}

	// this class should never call .free on iself, instead it should
	// call ModulationManager.remove with this instance's guiAddress a
	// the argument
	free {
		oscFunc.free;
		cb.free;
		group.free; // this frees the synths
		view.close;
		HIDManager.guis[guiAddress].assignmentButton.setState(false);
	}

}